package com.gestionscolaire.security;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Charge un Utilisateur depuis la base et l'expose au format attendu par Spring Security.
 * Le rôle métier (Role) devient l'autorité "ROLE_<nom_du_role>".
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;
    private final EtablissementRepository etablissementRepository;

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("Aucun utilisateur avec le login " + login));

        // Un établissement désactivé (cf. écran plateforme SUPER_ADMIN) bloque la connexion de
        // tous ses comptes. SUPER_ADMIN est exempté : son rattachement à un établissement n'est
        // qu'une contrainte technique de clé étrangère, pas une appartenance réelle.
        boolean etablissementActif = utilisateur.getRole() == Role.SUPER_ADMIN
                || etablissementRepository.findById(utilisateur.getEtablissementId())
                        .map(Etablissement::isStatutActif)
                        .orElse(false);

        boolean active = Boolean.TRUE.equals(utilisateur.getStatutActif()) && etablissementActif;
        boolean nonVerrouille = utilisateur.getVerrouilleJusqua() == null
                || utilisateur.getVerrouilleJusqua().isBefore(LocalDateTime.now());
        return new CustomUserDetails(
                utilisateur.getLogin(),
                utilisateur.getMotDePasseHash(),
                active,
                nonVerrouille,
                List.of(new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name())),
                utilisateur.isMotDePasseAChanger(),
                utilisateur.getSessionId());
    }
}
