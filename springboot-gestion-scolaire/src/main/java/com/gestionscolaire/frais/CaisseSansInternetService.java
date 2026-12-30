package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.EncaissementDto;
import com.gestionscolaire.dto.FraisDtos.RecuDto;
import com.gestionscolaire.dto.SansInternetDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.ModePaiement;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutRecuSansInternet;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Espèces reçues sans réseau. La famille a déjà son reçu : il est donc toujours gardé, même quand il contredit le compte de l'élève, et une
 * personne décide alors (règle 28). Chaque appareil numérote dans sa propre série, sans rupture (cahier V2, section 8).
 */
@Service
@RequiredArgsConstructor
public class CaisseSansInternetService {

    private static final String A_VERIFIER = "/ecole/paiements-scolarite?onglet=ma-caisse";

    private final PosteCaisseRepository posteRepository;
    private final RecuSansInternetRepository recuRepository;
    private final InscriptionSansInternetRepository ficheRepository;
    private final EtablissementRepository etablissementRepository;
    private final EleveRepository eleveRepository;
    private final ComptesScolarite comptes;
    private final EncaissementService encaissements;
    private final ReglageFraisService reglages;
    private final NotificationInterneService notifications;
    private final SecurityService securityService;
    private final AuteurCourant auteur;
    private final PlatformTransactionManager transactions;

    // --- Avant la coupure ---

    @Transactional
    public PreparationCaisseDto preparer(PosteDemandeDto dto) {
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        AnneeScolaire annee = ecole.getAnneeScolaireActive();
        if (!reglages.courant().isCaisseSansInternet() || annee == null) {
            return new PreparationCaisseDto(false, null, 0, ecole.getNom(), ecole.getAdresse(), ecole.getTelephone(), null, null, List.of());
        }
        PosteCaisse poste = poste(dto);
        return new PreparationCaisseDto(true, poste.getSerie(), poste.getDernier(), ecole.getNom(), ecole.getAdresse(), ecole.getTelephone(), annee.getId(), annee.getLibelle(),
                comptes.deTousLesInscrits(annee.getId()).stream().filter(c -> !c.parti()).map(c -> {
                    Eleve e = c.inscription().getEleve();
                    return new EleveCaisseDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), c.inscription().getClasse().getNom(), c.situation().resteAPayer(),
                            c.situation().grilleTarifaireAbsente(), !c.inscription().getStatut().estAdmis());
                }).toList());
    }

    private PosteCaisse poste(PosteDemandeDto dto) {
        UUID ecole = TenantContext.get();
        posteRepository.verrouiller(ecole);
        return posteRepository.findByEtablissementIdAndAppareil(ecole, dto.appareil()).orElseGet(() -> {
            String serie = serie(posteRepository.findByEtablissementIdOrderByCreeLe(ecole).size());
            PosteCaisse poste = posteRepository.save(PosteCaisse.builder().appareil(dto.appareil()).serie(serie).nom(dto.nom().trim()).creeParId(auteur.id()).creeLe(LocalDateTime.now()).build());
            auteur.tracer("POSTE_CAISSE", "PosteCaisse", poste.getId(), null, "série " + serie + ", " + poste.getNom());
            return poste;
        });
    }

    /** A, B… Z, puis AA, AB… */
    static String serie(int rang) {
        return (rang < 26 ? "" : serie(rang / 26 - 1)) + (char) ('A' + rang % 26);
    }

    // --- Au retour du réseau ---

    /** Un reçu envoyé de nouveau rend la même réponse. */
    public RecuSansInternetDto recevoir(RecuEnvoyeDto dto) {
        dans(() -> garder(dto));
        return enregistrer(dto.id(), new ReprendreRecuDto(null, null));
    }

    private void garder(RecuEnvoyeDto dto) {
        PosteCaisse poste = posteRepository.findByEtablissementIdAndAppareil(TenantContext.get(), dto.appareil())
                .orElseThrow(() -> new RegleGestionException("Cet appareil n'a pas de série de reçus."));
        posteRepository.verrouiller(TenantContext.get());
        Optional<RecuSansInternet> connu = recuRepository.findById(dto.id());
        if (connu.isPresent()) {
            securityService.verifierMemeEtablissement(connu.get().getEtablissementId());
            return;
        }
        if (dto.eleveId() != null) {
            securityService.verifierMemeEtablissement(eleveRepository.findById(dto.eleveId()).orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId())).getEtablissementId());
        }
        comptes.annee(dto.anneeScolaireId());
        if (recuRepository.existsByPosteIdAndNumero(poste.getId(), dto.numero())) {
            throw new RegleGestionException("Le reçu " + poste.getSerie() + "-" + dto.numero() + " existe déjà pour un autre paiement. Prévenez la direction.");
        }
        poste.setDernier(Math.max(poste.getDernier(), dto.numero()));
        LocalDateTime maintenant = LocalDateTime.now();
        // L'horloge d'un appareil peut avancer : un reçu n'est jamais daté de demain.
        LocalDateTime saisiLe = dto.saisiLe().isAfter(maintenant) ? maintenant : dto.saisiLe();
        recuRepository.save(RecuSansInternet.builder().id(dto.id()).poste(poste).numero(dto.numero()).eleveId(dto.eleveId()).inscriptionAttendue(dto.inscriptionAttendue())
                .eleveNom(dto.eleveNom().trim()).anneeScolaireId(dto.anneeScolaireId()).type(dto.type()).montant(dto.montant()).saisiLe(saisiLe).saisiPar(auteur.utilisateur()).recuLe(maintenant)
                .statut(StatutRecuSansInternet.A_VERIFIER).build());
    }

    /** Reprise d'un reçu à vérifier, par la personne qui l'a donné ou par la direction. */
    public RecuSansInternetDto reprendre(UUID id, ReprendreRecuDto dto) {
        return enregistrer(id, dto);
    }

    private RecuSansInternetDto enregistrer(UUID id, ReprendreRecuDto choix) {
        boolean premiere = Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(x -> recu(id).getMotif() == null));
        try {
            dans(() -> transformer(id, choix));
        } catch (RegleGestionException | ResourceNotFoundException e) {
            dans(() -> {
                RecuSansInternet r = recu(id);
                r.setMotif(e.getMessage());
                if (premiere) {
                    auteur.tracer("RECU_SANS_INTERNET_A_VERIFIER", "RecuSansInternet", id, null, r.numeroRecu() + ", " + Francs.ecrire(r.getMontant()) + " : " + e.getMessage());
                    notifications.signalerALaDirection("Reçu à vérifier", "Le reçu " + r.numeroRecu() + ", donné sans internet, ne correspond pas au compte de l'élève.", A_VERIFIER);
                }
            });
        }
        return new TransactionTemplate(transactions).execute(x -> presenter(recu(id)));
    }

    private void transformer(UUID id, ReprendreRecuDto choix) {
        RecuSansInternet r = recu(id);
        if (r.getStatut() != StatutRecuSansInternet.A_VERIFIER) {
            return;
        }
        if (r.getEleveId() == null) {
            r.setEleveId(ficheRepository.findById(r.getInscriptionAttendue()).map(InscriptionSansInternet::getEleveId)
                    .orElseThrow(() -> new RegleGestionException("L'inscription de " + r.getEleveNom() + " n'est pas encore enregistrée.")));
        }
        BigDecimal montant = choix.montant() == null ? r.getMontant() : choix.montant();
        if (montant.compareTo(r.getMontant()) > 0) {
            throw new RegleGestionException("La famille a versé " + Francs.ecrire(r.getMontant()) + " : enregistrez au plus cette somme.");
        }
        RecuDto paiement = encaissements.encaisserSansInternet(new EncaissementDto(r.getEleveId(), r.getAnneeScolaireId(), choix.type() != null ? choix.type() : r.getType(), montant, ModePaiement.ESPECES,
                null, r.getSaisiLe().toLocalDate(), null), r.getSaisiPar(), r.numeroRecu());
        r.setPaiementId(paiement.id());
        r.setStatut(StatutRecuSansInternet.ENREGISTRE);
        if (r.getMotif() != null) {
            BigDecimal rendu = r.getMontant().subtract(montant);
            trancher(r, rendu.signum() == 0 ? "Enregistré après vérification" : Francs.ecrire(montant) + " enregistrés, " + Francs.ecrire(rendu) + " à rendre à la famille");
        }
    }

    /** L'argent est rendu à la famille : une autre personne de la direction le confirme, et le numéro reste dans la série. */
    @Transactional
    public RecuSansInternetDto annuler(UUID id, String motif) {
        RecuSansInternet r = recu(id);
        if (r.getStatut() != StatutRecuSansInternet.A_VERIFIER) {
            throw new RegleGestionException("Ce reçu n'est plus à vérifier.");
        }
        if (r.getSaisiPar().getId().equals(auteur.id())) {
            throw new RegleGestionException("Vous avez donné ce reçu : une autre personne de la direction doit l'annuler.");
        }
        r.setStatut(StatutRecuSansInternet.ANNULE);
        trancher(r, motif.trim());
        return presenter(r);
    }

    private void trancher(RecuSansInternet r, String decision) {
        r.setMotif(decision);
        r.setTrancheParId(auteur.id());
        r.setTrancheLe(LocalDateTime.now());
        auteur.tracer("RECU_SANS_INTERNET_" + r.getStatut(), "RecuSansInternet", r.getId(), r.numeroRecu() + ", " + Francs.ecrire(r.getMontant()), decision);
    }

    /** La direction voit tout ; les autres, les reçus qu'ils ont donnés. */
    @Transactional(readOnly = true)
    public SuiviCaisseDto suivi() {
        UUID ecole = TenantContext.get(), moi = auteur.id();
        boolean direction = estDirection();
        List<RecuSansInternetDto> aVerifier = recuRepository.findByEtablissementIdAndStatutOrderBySaisiLe(ecole, StatutRecuSansInternet.A_VERIFIER).stream()
                .filter(r -> direction || r.getSaisiPar().getId().equals(moi)).map(this::presenter).toList();
        if (!direction) {
            return new SuiviCaisseDto(aVerifier, List.of());
        }
        Map<UUID, Set<Integer>> recus = recuRepository.numerosRecus(ecole).stream().collect(Collectors.groupingBy(n -> (UUID) n[0], Collectors.mapping(n -> (Integer) n[1], Collectors.toSet())));
        return new SuiviCaisseDto(aVerifier, posteRepository.findByEtablissementIdOrderByCreeLe(ecole).stream().map(p -> new PosteCaisseDto(p.getId(), p.getSerie(), p.getNom(), p.getDernier(),
                IntStream.rangeClosed(1, p.getDernier()).filter(n -> !recus.getOrDefault(p.getId(), Set.of()).contains(n)).boxed().toList())).toList());
    }

    private boolean estDirection() {
        return auteur.utilisateur().getRole() == Role.ADMINISTRATEUR;
    }

    private RecuSansInternet recu(UUID id) {
        RecuSansInternet r = recuRepository.verrouiller(id).orElseThrow(() -> new ResourceNotFoundException("Reçu", id));
        securityService.verifierMemeEtablissement(r.getEtablissementId());
        if (!r.getSaisiPar().getId().equals(auteur.id()) && !estDirection()) {
            throw new AccessDeniedException("Ce reçu a été donné par une autre personne.");
        }
        return r;
    }

    private RecuSansInternetDto presenter(RecuSansInternet r) {
        return new RecuSansInternetDto(r.getId(), r.numeroRecu(), r.getEleveNom(), r.getEleveId(), r.getMontant(), r.getSaisiLe(), r.getSaisiPar().getId(),
                r.getSaisiPar().getPrenom() + " " + r.getSaisiPar().getNom(), r.getStatut().name(), r.getMotif(), r.getPaiementId());
    }

    private void dans(Runnable action) {
        new TransactionTemplate(transactions).executeWithoutResult(x -> action.run());
    }
}
