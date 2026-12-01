package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Charge un Utilisateur depuis la base et l'expose au format attendu par Spring Security.
 * Le rôle métier (Role) devient l'autorité "ROLE_<nom_du_role>".
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("Aucun utilisateur avec le login " + login));

        return org.springframework.security.core.userdetails.User
                .withUsername(utilisateur.getLogin())
                .password(utilisateur.getMotDePasseHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name())))
                .disabled(!Boolean.TRUE.equals(utilisateur.getStatutActif()))
                .build();
    }
}
