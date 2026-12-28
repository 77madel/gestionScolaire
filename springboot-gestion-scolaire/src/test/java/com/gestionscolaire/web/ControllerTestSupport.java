package com.gestionscolaire.web;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.CustomAccessDeniedHandler;
import com.gestionscolaire.security.CustomUserDetailsService;
import com.gestionscolaire.security.JwtAuthenticationEntryPoint;
import com.gestionscolaire.security.JwtAuthenticationFilter;
import com.gestionscolaire.security.JwtService;
import com.gestionscolaire.security.SecurityConfig;
import com.gestionscolaire.security.CleApplication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

/**
 * Socle partagé des tests de contrôleur (@WebMvcTest) : importe les beans de sécurité réels de
 * l'application (SecurityConfig et ses dépendances) pour que les règles de rôle de
 * SecurityConfig.java et les @PreAuthorize de méthode s'appliquent réellement dans le test, sans
 * base de données - JwtService n'en a pas besoin, et CustomUserDetailsService (qui en a besoin)
 * voit ses deux repositories mockés ici.
 */
@Import({
        ControllerTestSupport.CleDeTest.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        CustomUserDetailsService.class,
        JwtService.class
})
public abstract class ControllerTestSupport {

    @TestConfiguration
    static class CleDeTest {

        @Bean
        CleApplication cleApplication() {
            return new CleApplication("Y2xlIGRlcyB0ZXN0cywgamFtYWlzIHV0aWxpc2VlIGFpbGxldXJzIHF1ZSBkYW5zIGNlIHByb2pldA==", null);
        }
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JwtService jwtService;

    @MockBean
    protected UtilisateurRepository utilisateurRepository;

    @MockBean
    protected EtablissementRepository etablissementRepository;

    /**
     * Génère un jeton réel (JwtService.genererToken) pour un compte de ce rôle, et fait en sorte
     * que CustomUserDetailsService (appelé par JwtAuthenticationFilter à chaque requête) le
     * retrouve - sans quoi le jeton serait rejeté comme s'il appartenait à un compte inexistant.
     */
    protected String jeton(String login, Role role) {
        UUID etablissementId = UUID.randomUUID();
        Utilisateur utilisateur = Utilisateur.builder()
                .id(UUID.randomUUID())
                .nom("Test")
                .prenom("Compte")
                .login(login)
                .motDePasseHash("hash")
                .role(role)
                .statutActif(Boolean.TRUE)
                .build();
        utilisateur.setEtablissementId(etablissementId);

        lenient().when(utilisateurRepository.findByLogin(login)).thenReturn(Optional.of(utilisateur));
        // Sauté par CustomUserDetailsService pour SUPER_ADMIN (pas d'appartenance réelle à un
        // établissement), mais ne coûte rien de le stubber aussi pour les autres rôles.
        lenient().when(etablissementRepository.findById(any(UUID.class)))
                .thenReturn(Optional.of(Etablissement.builder().id(etablissementId).statutActif(true).build()));

        return jwtService.genererToken(utilisateur);
    }
}
