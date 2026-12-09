package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un compte SUPER_ADMIN n'a aucun établissement courant (etablissementId null, cf.
 * Utilisateur.java) : le jeton doit rester généré/décodé sans exception dans ce cas, tout comme
 * pour un compte normal avec un établissement - cf. régression sur genererToken/extraireEtablissementId.
 */
class JwtServiceTest {

    private JwtService service() {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", "c2VjcmV0LWRlLWRldi1nZXN0aW9uLXNjb2xhaXJlLWNoYW5nZXotbW9pLWVuLXByb2R1Y3Rpb24tMjAyNg==");
        ReflectionTestUtils.setField(service, "expirationMs", 900000L);
        return service;
    }

    private Utilisateur utilisateur(UUID etablissementId) {
        Utilisateur u = new Utilisateur();
        u.setId(UUID.randomUUID());
        u.setLogin("compte.test");
        u.setNom("Dupont");
        u.setPrenom("Jean");
        u.setRole(Role.ADMINISTRATEUR);
        u.setEtablissementId(etablissementId);
        return u;
    }

    @Test
    void genererPuisExtraire_devraitRetrouverLEtablissement_siPresent() {
        JwtService jwtService = service();
        UUID etablissementId = UUID.randomUUID();
        String token = jwtService.genererToken(utilisateur(etablissementId));

        assertThat(jwtService.extraireEtablissementId(token)).isEqualTo(etablissementId);
    }

    @Test
    void genererPuisExtraire_devraitRenvoyerNull_siCompteSuperAdminSansEtablissement() {
        JwtService jwtService = service();
        Utilisateur superAdmin = utilisateur(null);
        superAdmin.setRole(Role.SUPER_ADMIN);

        String token = jwtService.genererToken(superAdmin);

        assertThat(jwtService.extraireEtablissementId(token)).isNull();
    }
}
