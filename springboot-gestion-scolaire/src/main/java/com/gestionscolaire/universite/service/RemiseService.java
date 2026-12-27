package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.TypeRemise;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.RemiseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Bourses, exonérations, remises et prises en charge : une personne saisit avec la décision, une autre valide (EF-FIN-08, RG-FIN-06). */
@Service
@RequiredArgsConstructor
@Transactional
public class RemiseService {

    private static final String DOSSIER = "universite/remises";

    private final RemiseRepository remiseRepository;
    private final InscriptionUniversitaireService inscriptionService;
    private final AnneeUniversitaireService anneeService;
    private final CompteEtudiant compteEtudiant;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final VueFinance vue;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public List<RemiseDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        return vue.remises(contexte.perimetre().parInscription(remiseRepository.parAnnee(anneeId), Remise::getInscriptionId));
    }

    /** Une part des frais ou un montant fixe, jamais les deux. */
    public RemiseDto saisir(UUID inscriptionId, TypeRemise type, Integer pourcentage, Long montant, String organisme, String motif, MultipartFile decision) {
        InscriptionUniversitaire inscription = inscriptionService.verrouillee(inscriptionId);
        if (inscription.getStatut() == StatutInscription.ANNULEE) {
            throw new RegleGestionException("Cette inscription est annulée.");
        }
        if ((pourcentage == null) == (montant == null)) {
            throw new RegleGestionException("Indiquez soit un pourcentage, soit un montant.");
        }
        if (pourcentage != null && (pourcentage < 1 || pourcentage > 100)) {
            throw new RegleGestionException("Le pourcentage va de 1 à 100.");
        }
        String raison = court(motif, 500, "Indiquez le motif, en 500 caractères au plus.");
        String payeur = AdmissionService.vide(organisme);
        if (payeur == null && (type == TypeRemise.PRISE_EN_CHARGE || type == TypeRemise.BOURSE)) {
            throw new RegleGestionException("Indiquez l'organisme qui " + (type == TypeRemise.BOURSE ? "accorde la bourse." : "paie."));
        }
        if (payeur != null) {
            court(payeur, 150, "Le nom de l'organisme dépasse 150 caractères.");
        }
        if (decision == null || decision.isEmpty()) {
            throw new RegleGestionException("Joignez la décision signée.");
        }
        Remise remise = Remise.builder().inscriptionId(inscriptionId).type(type).pourcentage(pourcentage).montant(montant == null ? 1 : montant).organisme(payeur).motif(raison)
                .statut(StatutRemise.A_VALIDER).saisieLe(LocalDateTime.now()).saisieParId(contexte.utilisateurId()).build();
        remise.setMontant(calculer(remise, inscription));
        remise.setFichier(pieceDeposee.ranger(DOSSIER, decision));
        remise.setNomFichier(PieceDeposee.nomAffichable(decision.getOriginalFilename(), "decision"));
        remiseRepository.saveAndFlush(remise);
        RemiseDto dto = presenter(remise);
        contexte.tracer("SAISIE_REMISE", "Remise", remise.getId(), null, dto.matricule() + " : " + type + " " + VueFinance.montant(remise.getMontant()));
        alerte.prevenir(Role.ADMINISTRATEUR, "Bourse ou remise à valider", dto.prenom() + " " + dto.nom() + " (" + dto.matricule() + ") : " + VueFinance.montant(remise.getMontant()) + ".",
                "/universite/remises");
        return dto;
    }

    public RemiseDto decider(UUID id, boolean accepte, String motif) {
        Remise remise = verrouillee(id);
        InscriptionUniversitaire inscription = inscriptionService.inscription(remise.getInscriptionId());
        if (remise.getStatut() != StatutRemise.A_VALIDER) {
            throw new RegleGestionException("Cette demande a déjà reçu une décision.");
        }
        if (accepte && remise.getSaisieParId() != null && remise.getSaisieParId().equals(contexte.utilisateurId())) {
            throw new RegleGestionException("Vous avez saisi cette demande : une autre personne de la direction doit la valider.");
        }
        String raison = AdmissionService.vide(motif);
        if (!accepte && raison == null) {
            throw new RegleGestionException("Indiquez le motif du refus.");
        }
        if (accepte) {
            if (inscription.getStatut() == StatutInscription.ANNULEE) {
                throw new RegleGestionException("Cette inscription est annulée.");
            }
            remise.setMontant(calculer(remise, inscription));
        }
        conclure(remise, accepte ? StatutRemise.VALIDEE : StatutRemise.REFUSEE, raison);
        if (accepte) {
            Eleve eleve = vue.eleves(List.of(inscription)).get(inscription.getEleveId());
            if (eleve.getUtilisateur() != null) {
                alerte.creer(eleve.getUtilisateur(), TypeNotificationInterne.INFO, "Frais réduits", "Une aide de " + VueFinance.montant(remise.getMontant())
                        + " est déduite de vos frais.", "/espace-eleve/paiements");
            }
        }
        return presenter(remise);
    }

    /** Une aide validée par erreur ou retirée par l'organisme : elle reste dans l'historique et ne compte plus. */
    public RemiseDto annuler(UUID id, String motif) {
        Remise remise = verrouillee(id);
        if (remise.getStatut() != StatutRemise.VALIDEE && remise.getStatut() != StatutRemise.A_VALIDER) {
            throw new RegleGestionException("Cette demande n'est plus en cours.");
        }
        conclure(remise, StatutRemise.ANNULEE, motif.trim());
        return presenter(remise);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier decision(UUID id) {
        Remise remise = remise(id);
        return new AdmissionService.Fichier(remise.getNomFichier(), remise.getFichier(), storageService.lire(remise.getFichier()));
    }

    private void conclure(Remise remise, StatutRemise statut, String motif) {
        contexte.tracer("DECISION_REMISE", "Remise", remise.getId(), remise.getStatut().name(), statut + " " + VueFinance.montant(remise.getMontant()) + (motif == null ? "" : " ; " + motif));
        remise.setStatut(statut);
        remise.setDecisionMotif(motif);
        remise.setDecideeLe(LocalDateTime.now());
        remise.setDecideeParId(contexte.utilisateurId());
        remiseRepository.saveAndFlush(remise);
    }

    /** Montant accordé sur les frais ; les aides ne dépassent jamais les frais. */
    private long calculer(Remise remise, InscriptionUniversitaire inscription) {
        CompteDto compte = compteEtudiant.etat(inscription).compte();
        long montant = remise.getPourcentage() == null ? remise.getMontant() : Math.round(inscription.getMontant() * remise.getPourcentage() / 100.0);
        if (montant < 1) {
            throw new RegleGestionException("Le montant doit être supérieur à zéro.");
        }
        if (montant > compte.du()) {
            throw new RegleGestionException("Cette aide dépasse ce que l'étudiant doit (" + VueFinance.montant(compte.du()) + " après les aides déjà validées).");
        }
        return montant;
    }

    private RemiseDto presenter(Remise remise) {
        return vue.remises(List.of(remise)).get(0);
    }

    private Remise remise(UUID id) {
        Remise remise = remiseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Remise", id));
        securityService.verifierMemeEtablissement(remise.getEtablissementId());
        return remise;
    }

    /** Deux décisions simultanées, sur cette aide ou une autre du même étudiant, passent l'une après l'autre. */
    private Remise verrouillee(UUID id) {
        contexte.verrouiller("remises");
        Remise remise = remise(id);
        inscriptionService.verrouillee(remise.getInscriptionId());
        return remise;
    }

    private static String court(String valeur, int longueur, String message) {
        String texte = AdmissionService.vide(valeur);
        if (texte == null || texte.length() > longueur) {
            throw new RegleGestionException(message);
        }
        return texte;
    }
}
