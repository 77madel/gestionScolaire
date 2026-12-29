package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.model.DevoirSoumission;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationInterneServiceImpl implements NotificationInterneService {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String LIEN_ABSENCES = "/espace-eleve/absences";
    private static final String LIEN_TRANSFERTS = "/ecole/transferts-eleves";

    private final NotificationInterneRepository notificationInterneRepository;
    private final TuteurRepository tuteurRepository;
    private final InscriptionRepository inscriptionRepository;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationInterne> findMesNotifications(UUID utilisateurId, TypeNotificationInterne type,
                                                             boolean nonLues, Pageable pageable) {
        return notificationInterneRepository.findMesNotifications(utilisateurId, type, nonLues, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long compterNonLues(UUID utilisateurId) {
        return notificationInterneRepository.countByDestinataireIdAndLueFalse(utilisateurId);
    }

    @Override
    public NotificationInterne marquerLue(UUID id, UUID utilisateurId) {
        NotificationInterne notification = notificationInterneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
        if (!notification.getDestinataire().getId().equals(utilisateurId)) {
            throw new AccessDeniedException("Cette notification ne vous appartient pas.");
        }
        notification.setLue(true);
        return notificationInterneRepository.save(notification);
    }

    @Override
    public void marquerToutLu(UUID utilisateurId) {
        notificationInterneRepository.marquerToutLu(utilisateurId);
    }

    @Override
    public void notifierNouvelleAbsence(Absence absence) {
        if (absence.getEleve() == null
                || (absence.getType() != TypeAbsence.ABSENCE && absence.getType() != TypeAbsence.RETARD)) {
            return;
        }
        boolean estRetard = absence.getType() == TypeAbsence.RETARD;
        String matiere = matiereDe(absence);
        String dateFormatee = absence.getDate().format(FORMAT_DATE);
        String lienCible = lienJournal(absence);

        String motEvenement = estRetard ? "retard" : "absence";
        String messageEleve = "Une " + motEvenement + " vous a été attribuée"
                + (matiere != null ? " en " + matiere : "") + " pour la séance du " + dateFormatee;
        String nomComplet = absence.getEleve().getPrenom() + " " + absence.getEleve().getNom();
        String messageParent = "Une " + motEvenement + " a été attribuée à " + nomComplet
                + (matiere != null ? " en " + matiere : "") + " pour la séance du " + dateFormatee;

        creerPourEleveEtTuteurs(absence, TypeNotificationInterne.ABSENCE, "Journal", messageEleve, messageParent, lienCible);
    }

    @Override
    public void notifierAbsenceJustifiee(Absence absence) {
        if (absence.getEleve() == null
                || (absence.getType() != TypeAbsence.ABSENCE && absence.getType() != TypeAbsence.RETARD)) {
            return;
        }
        boolean estRetard = absence.getType() == TypeAbsence.RETARD;
        String matiere = matiereDe(absence);
        String dateFormatee = absence.getDate().format(FORMAT_DATE);
        String lienCible = lienJournal(absence);

        String motEvenement = estRetard ? "retard" : "absence";
        String messageEleve = "Votre " + motEvenement + " du " + dateFormatee
                + (matiere != null ? " en " + matiere : "") + " a été justifié" + (estRetard ? "" : "e") + ".";
        String nomComplet = absence.getEleve().getPrenom() + " " + absence.getEleve().getNom();
        String messageParent = "Le " + (estRetard ? "retard" : "L'absence") + " de " + nomComplet
                + " du " + dateFormatee + (matiere != null ? " en " + matiere : "") + " a été justifié"
                + (estRetard ? "" : "e") + ".";

        creerPourEleveEtTuteurs(absence, TypeNotificationInterne.ABSENCE, "Journal", messageEleve, messageParent, lienCible);
    }

    @Override
    public void supprimerNotificationsAbsence(UUID absenceId) {
        notificationInterneRepository.deleteByTypeAndReferenceId(TypeNotificationInterne.ABSENCE, absenceId);
    }

    @Override
    public void notifierNouveauDevoir(Devoir devoir) {
        String titreMatiere = devoir.getMatiere().getLibelle();
        String message = "Nouveau devoir \"" + devoir.getTitre() + "\" en " + titreMatiere + ".";
        String lienCible = "/espace-eleve/devoirs";

        List<Inscription> inscriptions = inscriptionRepository.findAdmis(devoir.getClasse().getId());
        for (Inscription inscription : inscriptions) {
            Utilisateur compteEleve = inscription.getEleve().getUtilisateur();
            if (compteEleve != null) {
                creer(compteEleve, TypeNotificationInterne.DEVOIR, "Nouveau devoir", message, lienCible, devoir.getId());
            }
        }
    }

    @Override
    public void notifierSoumissionDevoir(DevoirSoumission soumission) {
        Utilisateur compteEnseignant = soumission.getDevoir().getEnseignant().getUtilisateur();
        if (compteEnseignant == null) {
            return;
        }
        String nomComplet = soumission.getEleve().getPrenom() + " " + soumission.getEleve().getNom();
        String message = nomComplet + " a soumis une réponse au devoir \"" + soumission.getDevoir().getTitre() + "\".";
        creer(compteEnseignant, TypeNotificationInterne.DEVOIR, "Devoir soumis", message,
                "/espace-enseignant/devoirs", soumission.getDevoir().getId());
    }

    @Override
    public void notifierCorrectionDevoir(DevoirSoumission soumission) {
        Utilisateur compteEleve = soumission.getEleve().getUtilisateur();
        if (compteEleve == null) {
            return;
        }
        String message = "Votre devoir \"" + soumission.getDevoir().getTitre() + "\" a été corrigé.";
        creer(compteEleve, TypeNotificationInterne.DEVOIR, "Devoir corrigé", message,
                "/espace-eleve/devoirs", soumission.getDevoir().getId());
    }

    @Override
    public void signaler(Utilisateur destinataire, String titre, String message, String lien, UUID referenceId) {
        creer(destinataire, TypeNotificationInterne.INFO, titre, message, lien, referenceId);
    }

    @Override
    public void signalerALaDirection(String titre, String message, String lien) {
        for (Utilisateur directeur : utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, TenantContext.get())) {
            if (!Boolean.TRUE.equals(directeur.getStatutActif())) {
                continue;
            }
            NotificationInterne enAttente = notificationInterneRepository.findFirstByDestinataireIdAndTitreAndLueFalseOrderByDateCreationDesc(directeur.getId(), titre).orElse(null);
            if (enAttente == null) {
                creer(directeur, TypeNotificationInterne.INFO, titre, message, lien, null);
            } else {
                enAttente.setMessage(message);
                enAttente.setDateCreation(LocalDateTime.now());
                notificationInterneRepository.save(enAttente);
            }
        }
    }

    @Override
    public void notifierPropositionTransfert(DemandeTransfertEleve demande) {
        String message = demande.getPrenom() + " " + demande.getNom() + " vous est proposé en transfert"
                + (demande.getMotif() != null && !demande.getMotif().isBlank() ? " (" + demande.getMotif() + ")" : "") + ".";
        for (Utilisateur admin : utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, demande.getEtablissementDestinationId())) {
            creerPourEtablissement(demande.getEtablissementDestinationId(), admin, TypeNotificationInterne.INFO,
                    "Demande de transfert", message, LIEN_TRANSFERTS, demande.getId());
        }
    }

    @Override
    public void notifierReponseTransfert(DemandeTransfertEleve demande) {
        boolean acceptee = demande.getStatut() == StatutDemandeTransfert.ACCEPTEE;
        String message = "Votre proposition de transfert de " + demande.getPrenom() + " " + demande.getNom()
                + " a été " + (acceptee ? "acceptée" : "refusée") + "."
                + (!acceptee && demande.getCommentaireReponse() != null && !demande.getCommentaireReponse().isBlank()
                        ? " Motif : " + demande.getCommentaireReponse() : "");
        for (Utilisateur admin : utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, demande.getEtablissementOrigineId())) {
            creerPourEtablissement(demande.getEtablissementOrigineId(), admin, TypeNotificationInterne.INFO,
                    acceptee ? "Transfert accepté" : "Transfert refusé", message, LIEN_TRANSFERTS, demande.getId());
        }
    }

    /** Nom de la matière entre guillemets, pour l'affichage dans le message de la notification. */
    private String matiereDe(Absence absence) {
        return absence.getCreneau() != null ? "« " + absence.getCreneau().getMatiere().getLibelle() + " »" : null;
    }

    /** Lien vers le journal d'absences, filtré sur la matière de la séance concernée si connue. */
    private String lienJournal(Absence absence) {
        String lien = LIEN_ABSENCES + "?eleveId=" + absence.getEleve().getId() + "&absenceId=" + absence.getId();
        if (absence.getCreneau() != null) {
            lien += "&matiereId=" + absence.getCreneau().getMatiere().getId();
        }
        return lien;
    }

    private void creerPourEleveEtTuteurs(Absence absence, TypeNotificationInterne type, String titre,
                                          String messageEleve, String messageParent, String lienCible) {
        Utilisateur compteEleve = absence.getEleve().getUtilisateur();
        if (compteEleve != null) {
            creer(compteEleve, type, titre, messageEleve, lienCible, absence.getId());
        }
        for (Tuteur tuteur : tuteurRepository.findPourAlertes(absence.getEleve().getId())) {
            if (tuteur.getUtilisateur() != null) {
                creer(tuteur.getUtilisateur(), type, titre, messageParent, lienCible, absence.getId());
            }
        }
    }

    private void creer(Utilisateur destinataire, TypeNotificationInterne type, String titre, String message,
                        String lienCible, UUID referenceId) {
        notificationInterneRepository.save(NotificationInterne.builder()
                .destinataire(destinataire)
                .type(type)
                .titre(titre)
                .message(message)
                .lienCible(lienCible)
                .referenceId(referenceId)
                .lue(false)
                .dateCreation(LocalDateTime.now())
                .build());
    }

    /**
     * Variante de creer() pour un destinataire d'un établissement potentiellement différent de
     * celui du TenantContext courant (ex. notifier l'origine d'un transfert alors que la requête
     * en cours s'exécute dans le tenant de la destination, et vice-versa). etablissementId est
     * posé explicitement avant persist : EntiteEtablissement.@PrePersist ne l'écrase que s'il est
     * encore null, donc cette valeur est bien respectée.
     */
    private void creerPourEtablissement(UUID etablissementId, Utilisateur destinataire, TypeNotificationInterne type,
                                         String titre, String message, String lienCible, UUID referenceId) {
        NotificationInterne notification = NotificationInterne.builder()
                .destinataire(destinataire)
                .type(type)
                .titre(titre)
                .message(message)
                .lienCible(lienCible)
                .referenceId(referenceId)
                .lue(false)
                .dateCreation(LocalDateTime.now())
                .build();
        notification.setEtablissementId(etablissementId);
        notificationInterneRepository.save(notification);
    }
}
