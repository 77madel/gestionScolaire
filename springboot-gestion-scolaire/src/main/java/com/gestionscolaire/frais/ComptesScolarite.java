package com.gestionscolaire.frais;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.CompteScolarite.Elements;
import com.gestionscolaire.frais.CompteScolarite.Tarif;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Réunit ce qu'il faut pour calculer le compte d'un élève, ou ceux de toute l'école en quelques lectures. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ComptesScolarite {

    private final EleveRepository eleveRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final GrilleTarifaireRepository grilleRepository;
    private final FraisAnnexeRepository annexeRepository;
    private final EcheanceScolariteRepository trancheRepository;
    private final EcheanceEleveRepository convenueRepository;
    private final RemiseScolariteRepository remiseRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final SortieEleveRepository sortieRepository;
    private final SecurityService securityService;

    public record Compte(Inscription inscription, SituationPaiementDto situation, boolean parti) {
    }

    public SituationPaiementDto situation(UUID eleveId, UUID anneeId) {
        return situation(eleveId, anneeId, LocalDate.now());
    }

    /** jour : les échéances d'avant ce jour sont dues ; tous les paiements comptent, même faits après. */
    public SituationPaiementDto situation(UUID eleveId, UUID anneeId, LocalDate jour) {
        Eleve eleve = eleveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        AnneeScolaire annee = annee(anneeId);
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeId).orElse(null);
        List<UUID> ids = inscription == null ? List.of() : List.of(inscription.getId());
        return CompteScolarite.calculer(new Elements(eleveId, annee, inscription, inscription == null ? Tarif.AUCUN : tarifs(anneeId).de(inscription.getClasse()),
                convenueRepository.findByInscriptionIdInOrderByDateEcheance(ids), remiseRepository.findByInscriptionIdInOrderByDemandeLe(ids),
                paiementRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeId), depart(eleve)), jour);
    }

    /** Tous les élèves admis de l'année, par ordre alphabétique. */
    public List<Compte> deLAnnee(UUID anneeId) {
        return calculer(anneeId, inscriptionRepository.findComptes(anneeId, TenantContext.get()));
    }

    /** Avec ceux dont l'inscription attend encore sa validation : ils peuvent déjà payer. */
    List<Compte> deTousLesInscrits(UUID anneeId) {
        return calculer(anneeId, inscriptionRepository.nonRefusees(anneeId, TenantContext.get()));
    }

    private List<Compte> calculer(UUID anneeId, List<Inscription> inscriptions) {
        AnneeScolaire annee = annee(anneeId);
        List<UUID> ids = inscriptions.stream().map(Inscription::getId).toList();
        Tarifs tarifs = tarifs(anneeId);
        Map<UUID, List<EcheanceEleve>> convenues = grouper(convenueRepository.findByInscriptionIdInOrderByDateEcheance(ids), EcheanceEleve::getInscriptionId);
        Map<UUID, List<RemiseScolarite>> remises = grouper(remiseRepository.findByInscriptionIdInOrderByDemandeLe(ids), r -> r.getInscription().getId());
        Map<UUID, List<PaiementScolarite>> paiements = grouper(paiementRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()), p -> p.getEleve().getId());
        LocalDate jour = LocalDate.now();
        return inscriptions.stream().map(i -> {
            LocalDate depart = depart(i.getEleve());
            return new Compte(i, CompteScolarite.calculer(new Elements(i.getEleve().getId(), annee, i, tarifs.de(i.getClasse()), convenues.getOrDefault(i.getId(), List.of()),
                    remises.getOrDefault(i.getId(), List.of()), paiements.getOrDefault(i.getEleve().getId(), List.of()), depart), jour), depart != null);
        }).toList();
    }

    AnneeScolaire annee(UUID id) {
        AnneeScolaire annee = anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
        securityService.verifierMemeEtablissement(annee.getEtablissementId());
        return annee;
    }

    private LocalDate depart(Eleve eleve) {
        return eleve.getStatutScolarite() == StatutScolarite.SORTI ? sortieRepository.findByEleveId(eleve.getId()).map(SortieEleve::getDateSortie).orElse(null) : null;
    }

    private static <T> Map<UUID, List<T>> grouper(List<T> elements, Function<T, UUID> cle) {
        return elements.stream().collect(Collectors.groupingBy(cle));
    }

    // --- Tarif d'une classe ---

    private Tarifs tarifs(UUID anneeId) {
        List<GrilleTarifaire> grilles = grilleRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get());
        return new Tarifs(grilles, grouper(annexeRepository.findByGrilleIdInOrderByTypeAscLibelleAsc(grilles.stream().map(GrilleTarifaire::getId).toList()), FraisAnnexe::getGrilleId),
                trancheRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()));
    }

    private record Tarifs(List<GrilleTarifaire> grilles, Map<UUID, List<FraisAnnexe>> annexes, List<EcheanceScolarite> tranches) {

        /** Le plus précis l'emporte : la classe, puis sa filière, puis son niveau. Montants et tranches se cherchent séparément. */
        Tarif de(Classe classe) {
            GrilleTarifaire grille = null;
            List<EcheanceScolarite> siennes = List.of();
            for (Portee portee : Portee.de(classe)) {
                if (grille == null) {
                    grille = grilles.stream().filter(g -> portee.equals(Portee.de(g))).findFirst().orElse(null);
                }
                if (siennes.isEmpty()) {
                    siennes = tranches.stream().filter(t -> portee.equals(Portee.de(t))).toList();
                }
            }
            return new Tarif(grille, grille == null ? List.of() : annexes.getOrDefault(grille.getId(), List.of()), siennes);
        }
    }

    /** À qui s'applique un tarif : une classe seule, ou un niveau avec ou sans filière. */
    record Portee(UUID niveau, UUID filiere, UUID classe) {

        static List<Portee> de(Classe c) {
            UUID niveau = c.getNiveau().getId();
            List<Portee> portees = new ArrayList<>(List.of(new Portee(null, null, c.getId())));
            if (c.getFiliere() != null) {
                portees.add(new Portee(niveau, c.getFiliere().getId(), null));
            }
            portees.add(new Portee(niveau, null, null));
            return portees;
        }

        static Portee de(GrilleTarifaire g) {
            return de(g.getNiveau(), g.getFiliere(), g.getClasse());
        }

        static Portee de(EcheanceScolarite e) {
            return de(e.getNiveau(), e.getFiliere(), e.getClasse());
        }

        static Portee de(Niveau niveau, Filiere filiere, Classe classe) {
            return classe != null ? new Portee(null, null, classe.getId()) : new Portee(niveau.getId(), filiere == null ? null : filiere.getId(), null);
        }
    }
}
