package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Prévient, dans l'application, des absences et des justificatifs (EF-PRE-07). */
@Component
@RequiredArgsConstructor
class AlertePresence {

    private final NotificationInterneRepository notificationRepository;
    private final UtilisateurRepository utilisateurRepository;

    /** Sans effet si l'étudiant n'a pas de compte. */
    void prevenirEtudiant(Utilisateur compte, String titre, String message) {
        if (compte != null) {
            creer(compte, titre, message, "/espace-eleve/absences");
        }
    }

    void prevenir(Role role, String titre, String message, String lien) {
        prevenir(role, TypeNotificationInterne.ABSENCE, titre, message, lien);
    }

    void prevenirPourInfo(Role role, String titre, String message, String lien) {
        prevenir(role, TypeNotificationInterne.INFO, titre, message, lien);
    }

    private void prevenir(Role role, TypeNotificationInterne type, String titre, String message, String lien) {
        utilisateurRepository.findByRoleAndEtablissementId(role, TenantContext.get()).stream().filter(u -> Boolean.TRUE.equals(u.getStatutActif()))
                .forEach(u -> creer(u, type, titre, message, lien));
    }

    private void creer(Utilisateur destinataire, String titre, String message, String lien) {
        creer(destinataire, TypeNotificationInterne.ABSENCE, titre, message, lien);
    }

    void creer(Utilisateur destinataire, TypeNotificationInterne type, String titre, String message, String lien) {
        notificationRepository.save(NotificationInterne.builder().destinataire(destinataire).type(type)
                .titre(titre).message(message).lienCible(lien).dateCreation(LocalDateTime.now()).build());
    }
}
