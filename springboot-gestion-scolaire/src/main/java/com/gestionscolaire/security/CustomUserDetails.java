package com.gestionscolaire.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;
import java.util.UUID;

/**
 * Porte en plus le drapeau motDePasseAChanger, lu par JwtAuthenticationFilter à chaque requête
 * pour bloquer tout le reste de l'application jusqu'au changement - cf. Utilisateur.motDePasseAChanger.
 * accountNonLocked n'est plus toujours vrai : un compte temporairement verrouillé après trop
 * d'échecs de connexion (cf. TentativeConnexionListener) fait échouer l'authentification avec
 * LockedException avant même la vérification du mot de passe.
 * sessionId : session active du compte, comparée à celle du jeton (un seul appareil à la fois).
 */
public class CustomUserDetails extends User {

    private final boolean motDePasseAChanger;
    private final UUID sessionId;

    public CustomUserDetails(String username, String password, boolean enabled, boolean accountNonLocked,
                              Collection<? extends GrantedAuthority> authorities,
                              boolean motDePasseAChanger) {
        this(username, password, enabled, accountNonLocked, authorities, motDePasseAChanger, null);
    }

    public CustomUserDetails(String username, String password, boolean enabled, boolean accountNonLocked,
                              Collection<? extends GrantedAuthority> authorities,
                              boolean motDePasseAChanger, UUID sessionId) {
        super(username, password, enabled, true, true, accountNonLocked, authorities);
        this.motDePasseAChanger = motDePasseAChanger;
        this.sessionId = sessionId;
    }

    public boolean isMotDePasseAChanger() {
        return motDePasseAChanger;
    }

    public UUID getSessionId() {
        return sessionId;
    }
}
