package com.gestionscolaire.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * Porte en plus le drapeau motDePasseAChanger, lu par JwtAuthenticationFilter à chaque requête
 * pour bloquer tout le reste de l'application jusqu'au changement - cf. Utilisateur.motDePasseAChanger.
 * accountNonLocked n'est plus toujours vrai : un compte temporairement verrouillé après trop
 * d'échecs de connexion (cf. TentativeConnexionListener) fait échouer l'authentification avec
 * LockedException avant même la vérification du mot de passe.
 */
public class CustomUserDetails extends User {

    private final boolean motDePasseAChanger;

    public CustomUserDetails(String username, String password, boolean enabled, boolean accountNonLocked,
                              Collection<? extends GrantedAuthority> authorities,
                              boolean motDePasseAChanger) {
        super(username, password, enabled, true, true, accountNonLocked, authorities);
        this.motDePasseAChanger = motDePasseAChanger;
    }

    public boolean isMotDePasseAChanger() {
        return motDePasseAChanger;
    }
}
