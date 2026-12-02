package com.gestionscolaire.security;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Un établissement désactivé (écran plateforme SUPER_ADMIN, cf. docs/MULTI_ETABLISSEMENT.md) doit
 * bloquer la connexion de TOUS ses comptes, sauf SUPER_ADMIN dont le rattachement à un
 * établissement n'est qu'une contrainte technique de clé étrangère, pas une appartenance réelle.
 */
@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private EtablissementRepository etablissementRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    private Utilisateur utilisateur(Role role, boolean compteActif, UUID etablissementId) {
        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setLogin("compte.test");
        utilisateur.setMotDePasseHash("hash");
        utilisateur.setRole(role);
        utilisateur.setStatutActif(compteActif);
        utilisateur.setEtablissementId(etablissementId);
        return utilisateur;
    }

    @Test
    void loadUserByUsername_devraitEchouer_siLoginInconnu() {
        when(utilisateurRepository.findByLogin("inconnu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customUserDetailsService.loadUserByUsername("inconnu"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void loadUserByUsername_neDevraitPasEtreDesactive_siCompteEtEtablissementActifs() {
        UUID etablissementId = UUID.randomUUID();
        Utilisateur utilisateur = utilisateur(Role.ADMINISTRATEUR, true, etablissementId);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(utilisateur));
        when(etablissementRepository.findById(etablissementId))
                .thenReturn(Optional.of(Etablissement.builder().id(etablissementId).statutActif(true).build()));

        UserDetails details = customUserDetailsService.loadUserByUsername("compte.test");

        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void loadUserByUsername_devraitEtreDesactive_siEtablissementDesactive() {
        UUID etablissementId = UUID.randomUUID();
        Utilisateur utilisateur = utilisateur(Role.ADMINISTRATEUR, true, etablissementId);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(utilisateur));
        when(etablissementRepository.findById(etablissementId))
                .thenReturn(Optional.of(Etablissement.builder().id(etablissementId).statutActif(false).build()));

        UserDetails details = customUserDetailsService.loadUserByUsername("compte.test");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void loadUserByUsername_devraitEtreDesactive_siCompteLuiMemeDesactive_memeEtablissementActif() {
        UUID etablissementId = UUID.randomUUID();
        Utilisateur utilisateur = utilisateur(Role.ADMINISTRATEUR, false, etablissementId);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(utilisateur));
        when(etablissementRepository.findById(etablissementId))
                .thenReturn(Optional.of(Etablissement.builder().id(etablissementId).statutActif(true).build()));

        UserDetails details = customUserDetailsService.loadUserByUsername("compte.test");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void loadUserByUsername_devraitResterActif_pourSuperAdmin_memeSiSonEtablissementTechniqueEstDesactive() {
        UUID etablissementTechnique = UUID.randomUUID();
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN, true, etablissementTechnique);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(superAdmin));

        UserDetails details = customUserDetailsService.loadUserByUsername("compte.test");

        assertThat(details.isEnabled()).isTrue();
    }
}
