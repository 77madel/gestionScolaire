package com.gestionscolaire.absences;

import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.acces.DroitsEcole;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Prévient ceux qui suivent les absences ; la direction seulement si personne d'autre ne le fait. */
@Component
@RequiredArgsConstructor
class Surveillance {

    private final UtilisateurRepository utilisateurRepository;
    private final DroitsEcole droits;
    private final NotificationInterneService notifications;

    void prevenir(String titre, String message, String lien) {
        List<Utilisateur> suivent = utilisateurRepository.findByEtablissementId(TenantContext.get()).stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatutActif()) && u.getRole() != Role.ADMINISTRATEUR && droits.de(u).contains(DroitEcole.ABSENCES_GERER)).toList();
        if (suivent.isEmpty()) {
            notifications.signalerALaDirection(titre, message, lien);
        }
        suivent.forEach(u -> notifications.signaler(u, titre, message, lien, null));
    }
}
