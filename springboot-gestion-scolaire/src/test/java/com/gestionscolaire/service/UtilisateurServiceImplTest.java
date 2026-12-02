package com.gestionscolaire.service;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.UtilisateurServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SUPER_ADMIN est un rôle plateforme (cf. docs/MULTI_ETABLISSEMENT.md), pas un rôle
 * d'établissement : cet écran de gestion des comptes ne doit jamais pouvoir le créer, le
 * modifier, le lister, ni même révéler son existence à l'administrateur de l'établissement
 * auquel il est techniquement rattaché (contrainte de clé étrangère, pas une appartenance).
 */
@ExtendWith(MockitoExtension.class)
class UtilisateurServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private UtilisateurServiceImpl utilisateurService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    private Utilisateur utilisateur(Role role) {
        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setId(UUID.randomUUID());
        utilisateur.setLogin("compte.test");
        utilisateur.setRole(role);
        utilisateur.setEtablissementId(UUID.randomUUID());
        return utilisateur;
    }

    @Test
    void create_devraitRefuser_siRoleSuperAdmin() {
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN);

        assertThatThrownBy(() -> utilisateurService.create(superAdmin))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(utilisateurRepository);
    }

    @Test
    void create_devraitReussir_siRoleNormal() {
        Utilisateur administrateur = utilisateur(Role.ADMINISTRATEUR);
        when(utilisateurRepository.existsByLogin(administrateur.getLogin())).thenReturn(false);
        when(utilisateurRepository.save(administrateur)).thenReturn(administrateur);

        assertThatCode(() -> utilisateurService.create(administrateur)).doesNotThrowAnyException();
        verify(utilisateurRepository).save(administrateur);
    }

    @Test
    void update_devraitRefuser_siRoleSuperAdmin() {
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN);

        assertThatThrownBy(() -> utilisateurService.update(UUID.randomUUID(), superAdmin))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(utilisateurRepository);
    }

    @Test
    void findById_devraitRefuser_siLeCompteTrouveEstSuperAdmin_memeSansVerifierLEtablissement() {
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN);
        when(utilisateurRepository.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));

        assertThatThrownBy(() -> utilisateurService.findById(superAdmin.getId()))
                .isInstanceOf(AccessDeniedException.class);
        // Le rejet est immédiat sur le rôle - verifierMemeEtablissement n'est même pas appelé.
        verifyNoInteractions(securityService);
    }

    @Test
    void findById_devraitDelegerLaVerificationDEtablissement_siCompteNormal() {
        Utilisateur administrateur = utilisateur(Role.ADMINISTRATEUR);
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));

        utilisateurService.findById(administrateur.getId());

        verify(securityService).verifierMemeEtablissement(administrateur.getEtablissementId());
    }

    @Test
    void findByLogin_devraitRefuser_siLeCompteTrouveEstSuperAdmin() {
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN);
        when(utilisateurRepository.findByLogin(superAdmin.getLogin())).thenReturn(Optional.of(superAdmin));

        assertThatThrownBy(() -> utilisateurService.findByLogin(superAdmin.getLogin()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void findByRole_devraitRefuser_siLeRoleDemandeEstSuperAdmin() {
        assertThatThrownBy(() -> utilisateurService.findByRole(Role.SUPER_ADMIN))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(utilisateurRepository);
    }

    @Test
    void findAll_devraitExclureSuperAdmin_etFiltrerParEtablissementCourant() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);

        utilisateurService.findAll();

        verify(utilisateurRepository).findByEtablissementIdAndRoleNot(etablissementId, Role.SUPER_ADMIN);
    }
}
