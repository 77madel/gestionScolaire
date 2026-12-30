package com.gestionscolaire.acces;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Prévient dans l'application ceux dont c'est le travail ; s'il n'y a personne, la direction. */
@Component
@RequiredArgsConstructor
public class DetenteursDroit {

    private final UtilisateurRepository utilisateurRepository;
    private final DroitsEcole droits;
    private final NotificationInterneService notifications;

    public void prevenir(DroitEcole droit, String titre, String message, String lien) {
        List<Utilisateur> eux = utilisateurRepository.findByEtablissementId(TenantContext.get()).stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatutActif()) && u.getRole() != Role.ADMINISTRATEUR && droits.de(u).contains(droit)).toList();
        if (eux.isEmpty()) {
            notifications.signalerALaDirection(titre, message, lien);
        }
        eux.forEach(u -> notifications.signaler(u, titre, message, lien, null));
    }
}
