package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.ComptesScolarite.Portee;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Frais d'un niveau, d'une filière ou d'une classe, enregistrés d'un seul geste avec leurs tranches (FRA-01, FRA-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class TarifService {

    /** Une tranche peut se payer un peu avant la rentrée. */
    private static final int MOIS_AVANT_LA_RENTREE = 6;

    private final GrilleTarifaireRepository grilleRepository;
    private final FraisAnnexeRepository annexeRepository;
    private final EcheanceScolariteRepository trancheRepository;
    private final NiveauRepository niveauRepository;
    private final FiliereRepository filiereRepository;
    private final ClasseRepository classeRepository;
    private final ComptesScolarite comptes;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<TarifDto> lister(UUID anneeId) {
        comptes.annee(anneeId);
        List<GrilleTarifaire> grilles = grilles(anneeId);
        Map<UUID, List<FraisAnnexe>> annexes = annexeRepository.findByGrilleIdInOrderByTypeAscLibelleAsc(grilles.stream().map(GrilleTarifaire::getId).toList()).stream()
                .collect(Collectors.groupingBy(FraisAnnexe::getGrilleId));
        List<EcheanceScolarite> tranches = trancheRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get());
        return grilles.stream().map(g -> new TarifDto(g.getId(), g.getNiveau().getId(), g.getNiveau().getLibelle(), g.getFiliere() == null ? null : g.getFiliere().getId(),
                g.getFiliere() == null ? null : g.getFiliere().getLibelle(), g.getClasse() == null ? null : g.getClasse().getId(), g.getClasse() == null ? null : g.getClasse().getNom(), anneeId,
                g.getMontantFraisInscription(), g.getMontantScolariteAnnuelle(),
                annexes.getOrDefault(g.getId(), List.of()).stream().map(a -> new AnnexeDto(a.getType(), a.getLibelle(), a.getMontant(), a.getDateEcheance())).toList(),
                tranches.stream().filter(t -> Portee.de(t).equals(Portee.de(g))).map(t -> new TrancheDto(t.getLibelle(), t.getDateEcheance(), t.getMontant())).toList())).toList();
    }

    /** Crée ou remplace le tarif de cette portée. */
    public List<TarifDto> enregistrer(TarifDto dto) {
        AnneeScolaire annee = comptes.annee(dto.anneeScolaireId());
        Classe classe = dto.classeId() == null ? null : trouver(classeRepository.findById(dto.classeId()), "Classe", dto.classeId());
        if (classe == null && dto.niveauId() == null) {
            throw new RegleGestionException("Choisissez le niveau ou la classe.");
        }
        if (classe != null && !classe.getAnneeScolaire().getId().equals(annee.getId())) {
            throw new RegleGestionException("Cette classe n'est pas de l'année choisie.");
        }
        Niveau niveau = classe != null ? classe.getNiveau() : trouver(niveauRepository.findById(dto.niveauId()), "Niveau", dto.niveauId());
        Filiere filiere = classe != null || dto.filiereId() == null ? null : trouver(filiereRepository.findById(dto.filiereId()), "Filière", dto.filiereId());
        verifierTranches(dto.tranches(), dto.montantScolariteAnnuelle(), annee);
        if (dto.annexes().stream().anyMatch(a -> a.type() == TypePaiement.FRAIS_INSCRIPTION || a.type() == TypePaiement.TRANCHE_SCOLARITE)) {
            throw new RegleGestionException("L'inscription et la scolarité ont leur propre case.");
        }
        if (dto.annexes().stream().anyMatch(a -> a.type() == TypePaiement.AUTRE && (a.libelle() == null || a.libelle().isBlank()))) {
            throw new RegleGestionException("Donnez un nom à chaque autre frais.");
        }
        dto.annexes().stream().filter(a -> a.dateEcheance() != null).forEach(a -> verifierDate(a.dateEcheance(), annee));

        Portee portee = Portee.de(niveau, filiere, classe);
        GrilleTarifaire grille = grilles(annee.getId()).stream().filter(g -> portee.equals(Portee.de(g))).findFirst()
                .orElseGet(() -> GrilleTarifaire.builder().niveau(niveau).filiere(filiere).classe(classe).anneeScolaire(annee).build());
        String avant = grille.getId() == null ? null : resume(grille);
        grille.setMontantFraisInscription(dto.montantFraisInscription());
        grille.setMontantScolariteAnnuelle(dto.montantScolariteAnnuelle());
        GrilleTarifaire enregistree = grilleRepository.saveAndFlush(grille);
        annexeRepository.deleteByGrilleId(enregistree.getId());
        effacerTranches(annee.getId(), portee);
        dto.annexes().forEach(a -> annexeRepository.save(FraisAnnexe.builder().grilleId(enregistree.getId()).type(a.type())
                .libelle(a.libelle() == null || a.libelle().isBlank() ? a.type().libelle() : a.libelle().trim()).montant(a.montant()).dateEcheance(a.dateEcheance()).build()));
        dto.tranches().forEach(t -> trancheRepository.save(EcheanceScolarite.builder().niveau(niveau).filiere(filiere).classe(classe).anneeScolaire(annee).libelle(t.libelle().trim())
                .dateEcheance(t.dateEcheance()).montant(t.montant()).build()));
        auteur.tracer("TARIF_ENREGISTRE", "GrilleTarifaire", enregistree.getId(), avant, nom(enregistree) + " : " + resume(enregistree) + ", "
                + dto.annexes().size() + " autre(s) frais, " + dto.tranches().size() + " tranche(s)");
        annexeRepository.flush();
        return lister(annee.getId());
    }

    public void supprimer(UUID id) {
        GrilleTarifaire grille = trouver(grilleRepository.findById(id), "Tarif", id);
        annexeRepository.deleteByGrilleId(id);
        effacerTranches(grille.getAnneeScolaire().getId(), Portee.de(grille));
        grilleRepository.delete(grille);
        auteur.tracer("TARIF_SUPPRIME", "GrilleTarifaire", id, nom(grille) + " : " + resume(grille), null);
    }

    /** Les tranches font exactement la somme à payer, dans l'ordre et pendant l'année. */
    static void verifierTranches(List<TrancheDto> tranches, BigDecimal total, AnneeScolaire annee) {
        if (tranches.isEmpty()) {
            return;
        }
        BigDecimal somme = CompteScolarite.somme(tranches.stream().map(TrancheDto::montant));
        if (somme.compareTo(total) != 0) {
            throw new RegleGestionException("Les tranches font " + Francs.ecrire(somme) + " et la scolarité " + Francs.ecrire(total) + " : les deux doivent être égales.");
        }
        tranches.forEach(t -> verifierDate(t.dateEcheance(), annee));
    }

    private static void verifierDate(LocalDate date, AnneeScolaire annee) {
        if (date.isAfter(annee.getDateFin()) || date.isBefore(annee.getDateDebut().minusMonths(MOIS_AVANT_LA_RENTREE))) {
            throw new RegleGestionException("La date du " + date.format(Francs.DATE) + " n'est pas dans l'année " + annee.getLibelle() + ".");
        }
    }

    private void effacerTranches(UUID anneeId, Portee portee) {
        trancheRepository.deleteAllInBatch(trancheRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream().filter(t -> portee.equals(Portee.de(t))).toList());
    }

    private List<GrilleTarifaire> grilles(UUID anneeId) {
        return grilleRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get());
    }

    private <T extends EntiteEtablissement> T trouver(java.util.Optional<T> element, String nom, UUID id) {
        T trouve = element.orElseThrow(() -> new ResourceNotFoundException(nom, id));
        securityService.verifierMemeEtablissement(trouve.getEtablissementId());
        return trouve;
    }

    private static String nom(GrilleTarifaire g) {
        return g.getClasse() != null ? g.getClasse().getNom() : g.getNiveau().getLibelle() + (g.getFiliere() == null ? "" : ", " + g.getFiliere().getLibelle());
    }

    private static String resume(GrilleTarifaire g) {
        return "inscription " + Francs.ecrire(g.getMontantFraisInscription()) + ", scolarité " + Francs.ecrire(g.getMontantScolariteAnnuelle());
    }
}
