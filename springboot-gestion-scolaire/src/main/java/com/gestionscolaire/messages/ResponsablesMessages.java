package com.gestionscolaire.messages;

import com.gestionscolaire.acces.*;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Ceux qui répondent aux familles : le secrétariat s'il en a le droit, sinon les autres, sinon la direction. */
@Component
@RequiredArgsConstructor
class ResponsablesMessages {

    private final UtilisateurRepository utilisateurRepository;
    private final DroitsEcole droits;
    private final NotificationInterneService notifications;

    void prevenir(String titre, String message, String lien) {
        List<Utilisateur> tous = utilisateurRepository.findByEtablissementId(TenantContext.get()).stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatutActif()) && u.getRole() != Role.ADMINISTRATEUR && droits.de(u).contains(DroitEcole.ANNONCES)).toList();
        List<Utilisateur> secretariat = tous.stream().filter(u -> u.getRole() == Role.SECRETARIAT).toList();
        List<Utilisateur> choisis = secretariat.isEmpty() ? tous : secretariat;
        if (choisis.isEmpty()) {
            notifications.signalerALaDirection(titre, message, lien);
        }
        choisis.forEach(u -> notifications.signaler(u, titre, message, lien, null));
    }
}
