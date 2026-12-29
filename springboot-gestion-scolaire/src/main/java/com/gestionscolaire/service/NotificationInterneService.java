package com.gestionscolaire.service;

import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.model.DevoirSoumission;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Fil d'actualité in-app (page "Mes notifications") : génère et expose les cartes de
 * notification affichées à l'élève et à ses tuteurs, indépendamment des envois SMS/e-mail
 * déjà gérés par {@link NotificationService}.
 */
public interface NotificationInterneService {

    Page<NotificationInterne> findMesNotifications(UUID utilisateurId, TypeNotificationInterne type,
                                                     boolean nonLues, Pageable pageable);

    long compterNonLues(UUID utilisateurId);

    /** @throws org.springframework.security.access.AccessDeniedException si la notification n'appartient pas à cet utilisateur. */
    NotificationInterne marquerLue(UUID id, UUID utilisateurId);

    void marquerToutLu(UUID utilisateurId);

    /** Notifie l'élève et ses tuteurs ayant un compte d'une nouvelle absence/retard - cf. ABS-06. */
    void notifierNouvelleAbsence(Absence absence);

    /** Notifie l'élève et ses tuteurs qu'une absence/retard vient d'être justifié. */
    void notifierAbsenceJustifiee(Absence absence);

    /** Supprime les notifications liées à une absence supprimée. */
    void supprimerNotificationsAbsence(UUID absenceId);

    /** Un message du fil d'actualité, pour un membre du personnel. */
    void signaler(com.gestionscolaire.model.Utilisateur destinataire, String titre, String message, String lien, UUID referenceId);

    /** Comme signaler, pour toute la direction ; un message du même titre pas encore lu est mis à jour au lieu d'être répété. */
    void signalerALaDirection(String titre, String message, String lien);

    /** Notifie chaque élève (avec compte) inscrit VALIDE dans la classe du devoir, qu'un nouveau devoir a été déposé. */
    void notifierNouveauDevoir(Devoir devoir);

    /** Notifie l'enseignant auteur du devoir qu'un élève vient de soumettre (ou re-soumettre) sa réponse. */
    void notifierSoumissionDevoir(DevoirSoumission soumission);

    /** Notifie l'élève que sa soumission vient d'être corrigée. */
    void notifierCorrectionDevoir(DevoirSoumission soumission);

    /**
     * Notifie chaque ADMINISTRATEUR de l'établissement destinataire qu'un transfert d'élève leur
     * est proposé - cf. DemandeTransfertEleveService.proposer. Créée côté destination : seul
     * endroit (avec notifierReponseTransfert) où ce service écrit délibérément une notification
     * pour un établissement différent de celui du TenantContext courant.
     */
    void notifierPropositionTransfert(DemandeTransfertEleve demande);

    /**
     * Notifie chaque ADMINISTRATEUR de l'établissement d'origine de la réponse (acceptation ou
     * refus) à sa proposition de transfert - cf. DemandeTransfertEleveService.accepter/refuser.
     */
    void notifierReponseTransfert(DemandeTransfertEleve demande);
}
