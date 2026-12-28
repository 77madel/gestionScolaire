package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Protection contre le brute force sur /api/auth/login : s'appuie sur les événements que Spring
 * Security publie déjà pour chaque tentative (aucun code à ajouter dans AuthController). Un login
 * inexistant déclenche aussi AuthenticationFailureBadCredentialsEvent (Spring Security masque
 * volontairement la différence avec un mauvais mot de passe, cf. hideUserNotFoundExceptions) -
 * dans ce cas il n'y a simplement aucune ligne à incrémenter, pas d'erreur.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TentativeConnexionListener {

    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    @Value("${app.securite.tentatives-max-connexion}")
    private int tentativesMax;

    @Value("${app.securite.duree-verrouillage-minutes}")
    private long dureeVerrouillageMinutes;

    @EventListener
    public void surEchec(AuthenticationFailureBadCredentialsEvent evenement) {
        String login = evenement.getAuthentication().getName();
        utilisateurRepository.findByLogin(login).ifPresent(utilisateur -> {
            // Déjà verrouillé : CustomUserDetails.isAccountNonLocked() aurait de toute façon
            // rejeté la tentative avant la vérification du mot de passe - rien à incrémenter.
            if (utilisateur.getVerrouilleJusqua() != null && utilisateur.getVerrouilleJusqua().isAfter(LocalDateTime.now())) {
                return;
            }
            int tentatives = utilisateur.getTentativesEchoueesConnexion() + 1;
            if (tentatives >= tentativesMax) {
                utilisateur.setVerrouilleJusqua(LocalDateTime.now().plusMinutes(dureeVerrouillageMinutes));
                utilisateur.setTentativesEchoueesConnexion(0);
                log.warn("Compte {} verrouillé {} minutes après {} échecs de connexion successifs.",
                        login, dureeVerrouillageMinutes, tentativesMax);
            } else {
                utilisateur.setTentativesEchoueesConnexion(tentatives);
            }
            utilisateurRepository.save(utilisateur);
            tracerConnexion(utilisateur, "CONNEXION_ECHOUEE");
        });
    }

    @EventListener
    public void surSucces(AuthenticationSuccessEvent evenement) {
        String login = evenement.getAuthentication().getName();
        utilisateurRepository.findByLogin(login).ifPresent(utilisateur -> {
            if (utilisateur.getTentativesEchoueesConnexion() > 0 || utilisateur.getVerrouilleJusqua() != null) {
                utilisateur.setTentativesEchoueesConnexion(0);
                utilisateur.setVerrouilleJusqua(null);
                utilisateurRepository.save(utilisateur);
            }
        });
    }

    /** Appelé quand la session s'ouvre : un mot de passe bon ne suffit pas toujours (double authentification). */
    public void tracerReussite(Utilisateur utilisateur) {
        tracerConnexion(utilisateur, "CONNEXION_REUSSIE");
    }

    /**
     * À ce stade de la requête, TenantContext n'est pas forcément positionné sur l'établissement
     * du compte qui se connecte - on le positionne nous-mêmes temporairement, comme le fait
     * BulletinSchedulerJob pour les traitements qui itèrent sur plusieurs établissements.
     */
    private void tracerConnexion(Utilisateur utilisateur, String action) {
        TenantContext.set(utilisateur.getEtablissementId());
        try {
            journalAuditService.tracer(utilisateur, action, "Utilisateur", utilisateur.getId(), null, null);
        } finally {
            TenantContext.clear();
        }
    }
}
