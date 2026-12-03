package com.gestionscolaire.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * Porte en plus le drapeau motDePasseAChanger, lu par JwtAuthenticationFilter à chaque requête
 * pour bloquer tout le reste de l'application jusqu'au changement - cf. Utilisateur.motDePasseAChanger.
 */
public class CustomUserDetails extends User {

    private final boolean motDePasseAChanger;

    public CustomUserDetails(String username, String password, boolean enabled,
                              Collection<? extends GrantedAuthority> authorities,
                              boolean motDePasseAChanger) {
        super(username, password, enabled, true, true, true, authorities);
        this.motDePasseAChanger = motDePasseAChanger;
    }

    public boolean isMotDePasseAChanger() {
        return motDePasseAChanger;
    }
}
