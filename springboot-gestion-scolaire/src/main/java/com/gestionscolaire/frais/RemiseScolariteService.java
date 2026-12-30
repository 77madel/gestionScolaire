package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.dto.SituationPaiementDto.PosteDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutRemiseScolarite;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Remises, bourses, fratrie et prises en charge : demandées par qui encaisse, accordées par la direction (FRA-03, FRA-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class RemiseScolariteService {

    static final String A_DECIDER = "/ecole/paiements-scolarite?onglet=a-decider";

    private final RemiseScolariteRepository remiseRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveTuteurRepository lienRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final ComptesScolarite comptes;
    private final ReglageFraisService reglageService;
    private final NotificationInterneService notifications;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public RemisesEleveDto deLEleve(UUID inscriptionId) {
        Inscription i = inscription(inscriptionId);
        List<PaiementScolarite> paiements = paiementRepository.findByEleveIdAndAnneeScolaireId(i.getEleve().getId(), i.getAnneeScolaire().getId());
        List<String> fratrie = fratrie(i);
        int pourcentage = reglageService.courant().getFratriePourcentage();
        BigDecimal scolarite = poste(i, TypePaiement.TRANCHE_SCOLARITE).map(PosteDto::brut).orElse(BigDecimal.ZERO);
        return new RemisesEleveDto(remiseRepository.findByInscriptionIdInOrderByDemandeLe(List.of(inscriptionId)).stream()
                .map(r -> PresentationFrais.remise(r, CompteScolarite.verse(r, paiements))).toList(), fratrie,
                fratrie.isEmpty() ? BigDecimal.ZERO : scolarite.multiply(BigDecimal.valueOf(pourcentage)).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP));
    }

    /** Toutes celles de l'année, pour suivre surtout ce que l'État et les organismes doivent encore. */
    @Transactional(readOnly = true)
    public List<RemiseDto> deLAnnee(UUID anneeId) {
        comptes.annee(anneeId);
        List<PaiementScolarite> paiements = paiementRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream().filter(p -> p.getPriseEnCharge() != null).toList();
        return remiseRepository.findByInscriptionAnneeScolaireIdAndEtablissementIdOrderByDemandeLeDesc(anneeId, TenantContext.get()).stream()
                .map(r -> PresentationFrais.remise(r, CompteScolarite.verse(r, paiements))).toList();
    }

    @Transactional(readOnly = true)
    public List<RemiseDto> demandees() {
        return remiseRepository.findByEtablissementIdAndStatutOrderByDemandeLe(TenantContext.get(), StatutRemiseScolarite.DEMANDEE).stream().map(r -> PresentationFrais.remise(r, BigDecimal.ZERO)).toList();
    }

    /** Accordée tout de suite quand c'est la direction qui la saisit. */
    public RemiseDto demander(RemiseSaisieDto dto) {
        Inscription i = inscription(dto.inscriptionId());
        if (i.getStatut() == StatutDossier.REJETE) {
            throw new RegleGestionException("Cette inscription est refusée.");
        }
        String organisme = dto.organisme() == null || dto.organisme().isBlank() ? null : dto.organisme().trim();
        if (dto.type().estPriseEnCharge() && organisme == null) {
            throw new RegleGestionException("Indiquez qui paie à la place de la famille.");
        }
        Utilisateur moi = auteur.utilisateur();
        RemiseScolarite remise = RemiseScolarite.builder().inscription(i).type(dto.type()).frais(dto.frais()).montant(dto.montant()).organisme(dto.type().estPriseEnCharge() ? organisme : null)
                .motif(dto.motif().trim()).statut(StatutRemiseScolarite.DEMANDEE).demandePar(moi).demandeLe(LocalDateTime.now()).build();
        verifier(remise);
        boolean direction = moi.getRole() == Role.ADMINISTRATEUR;
        if (direction) {
            decider(remise, StatutRemiseScolarite.ACCORDEE, null);
        }
        remiseRepository.saveAndFlush(remise);
        auteur.tracer(direction ? "REMISE_ACCORDEE" : "REMISE_DEMANDEE", "RemiseScolarite", remise.getId(), null, resume(remise));
        if (!direction) {
            int attente = demandees().size();
            notifications.signalerALaDirection("Réductions demandées", attente == 1 ? "Une réduction attend votre réponse." : attente + " réductions attendent votre réponse.", A_DECIDER);
        }
        return PresentationFrais.remise(remise, BigDecimal.ZERO);
    }

    public RemiseDto accorder(UUID id) {
        RemiseScolarite remise = enAttente(id);
        verifier(remise);
        decider(remise, StatutRemiseScolarite.ACCORDEE, null);
        return repondre(remise, "REMISE_ACCORDEE", "Réduction accordée");
    }

    public RemiseDto refuser(UUID id, String motif) {
        RemiseScolarite remise = enAttente(id);
        decider(remise, StatutRemiseScolarite.REFUSEE, motif.trim());
        return repondre(remise, "REMISE_REFUSEE", "Réduction refusée");
    }

    /** La somme est de nouveau due par la famille. */
    public RemiseDto retirer(UUID id, String motif) {
        RemiseScolarite remise = remise(id);
        if (remise.getStatut() != StatutRemiseScolarite.ACCORDEE) {
            throw new RegleGestionException("Seule une réduction accordée se retire.");
        }
        if (paiementRepository.existsByPriseEnChargeIdAndAnnuleLeIsNull(id)) {
            throw new RegleGestionException("Cet organisme a déjà versé de l'argent : annulez d'abord ses reçus.");
        }
        decider(remise, StatutRemiseScolarite.RETIREE, motif.trim());
        return repondre(remise, "REMISE_RETIREE", "Réduction retirée");
    }

    // --- Outils ---

    private void decider(RemiseScolarite remise, StatutRemiseScolarite statut, String reponse) {
        remise.setStatut(statut);
        remise.setDecidePar(auteur.utilisateur());
        remise.setDecideLe(LocalDateTime.now());
        remise.setReponse(reponse);
    }

    private RemiseDto repondre(RemiseScolarite remise, String action, String titre) {
        auteur.tracer(action, "RemiseScolarite", remise.getId(), null, resume(remise) + (remise.getReponse() == null ? "" : " : " + remise.getReponse()));
        Utilisateur demandeur = remise.getDemandePar();
        if (demandeur != null && !demandeur.getId().equals(auteur.id())) {
            notifications.signaler(demandeur, titre, resume(remise) + (remise.getReponse() == null ? "." : " : " + remise.getReponse()),
                    "/ecole/paiements-scolarite?eleve=" + remise.getInscription().getEleve().getId(), remise.getId());
        }
        return PresentationFrais.remise(remise, BigDecimal.ZERO);
    }

    /** On ne réduit que ce que la famille doit encore. */
    private void verifier(RemiseScolarite remise) {
        BigDecimal reste = poste(remise.getInscription(), remise.getFrais()).map(PosteDto::reste).orElse(BigDecimal.ZERO);
        if (remise.getMontant().compareTo(reste) > 0) {
            throw new RegleGestionException(reste.signum() == 0 ? "La famille ne doit rien pour « " + remise.getFrais().libelle() + " » : il n'y a rien à réduire."
                    : "La famille ne doit plus que " + Francs.ecrire(reste) + " pour « " + remise.getFrais().libelle() + " » : la réduction ne peut pas dépasser cette somme.");
        }
    }

    private java.util.Optional<PosteDto> poste(Inscription i, TypePaiement frais) {
        return comptes.situation(i.getEleve().getId(), i.getAnneeScolaire().getId()).postes().stream().filter(p -> p.type() == frais).findFirst();
    }

    /** Enfants des mêmes responsables, inscrits la même année. */
    private List<String> fratrie(Inscription i) {
        UUID eleveId = i.getEleve().getId();
        List<UUID> responsables = lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleveId).stream().map(l -> l.getTuteur().getId()).toList();
        return lienRepository.findByTuteurIdIn(responsables).stream().map(EleveTuteur::getEleve).filter(e -> !e.getId().equals(eleveId))
                .collect(java.util.stream.Collectors.toMap(Eleve::getId, e -> e, (a, b) -> a, java.util.LinkedHashMap::new)).values().stream()
                .filter(e -> inscriptionRepository.existsByEleveIdAndAnneeScolaireId(e.getId(), i.getAnneeScolaire().getId())).map(PresentationFrais::nom).toList();
    }

    private RemiseScolarite enAttente(UUID id) {
        RemiseScolarite remise = remise(id);
        if (remise.getStatut() != StatutRemiseScolarite.DEMANDEE) {
            throw new RegleGestionException("Cette demande a déjà reçu une réponse.");
        }
        return remise;
    }

    private RemiseScolarite remise(UUID id) {
        RemiseScolarite remise = remiseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réduction", id));
        securityService.verifierMemeEtablissement(remise.getEtablissementId());
        return remise;
    }

    private Inscription inscription(UUID id) {
        Inscription i = inscriptionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(i.getEtablissementId());
        return i;
    }

    private static String resume(RemiseScolarite r) {
        return r.getType().libelle() + (r.getOrganisme() == null ? "" : " (" + r.getOrganisme() + ")") + ", " + Francs.ecrire(r.getMontant()) + " sur « " + r.getFrais().libelle() + " » pour "
                + PresentationFrais.nom(r.getInscription().getEleve());
    }
}
