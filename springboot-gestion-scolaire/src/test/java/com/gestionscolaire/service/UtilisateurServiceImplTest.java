package com.gestionscolaire.service;

import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.RefreshTokenService;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.UtilisateurServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailGateway emailGateway;

    @Mock
    private SecurityService securityService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private ReinitialisationMotDePasseService reinitialisationMotDePasseService;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private ObjectProvider<ExtensionSecurite> extensionSecurite;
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

    /** Une école n'a pas d'écran de bibliothèque. */
    @Test
    void leRoleBibliothecaire_nExisteQueDansUneUniversite() {
        Utilisateur bibliothecaire = utilisateur(Role.BIBLIOTHECAIRE);
        TenantContext.set(bibliothecaire.getEtablissementId());
        Etablissement etablissement = new Etablissement();
        etablissement.setProfil(ProfilEtablissement.SECONDAIRE);
        when(etablissementRepository.findById(bibliothecaire.getEtablissementId())).thenReturn(Optional.of(etablissement));

        assertThatThrownBy(() -> utilisateurService.create(bibliothecaire)).isInstanceOf(RegleGestionException.class);
        assertThatThrownBy(() -> utilisateurService.update(UUID.randomUUID(), bibliothecaire)).isInstanceOf(RegleGestionException.class);
        verifyNoInteractions(utilisateurRepository);

        etablissement.setProfil(ProfilEtablissement.UNIVERSITE);
        when(utilisateurRepository.save(bibliothecaire)).thenReturn(bibliothecaire);
        assertThatCode(() -> utilisateurService.create(bibliothecaire)).doesNotThrowAnyException();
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

    /** Sans ça, un compte désactivé pouvait continuer à renouveler indéfiniment son jeton d'accès via /api/auth/refresh. */
    @Test
    void desactiverCompte_devraitRevoquerTousLesRefreshTokens() {
        Utilisateur administrateur = utilisateur(Role.ADMINISTRATEUR);
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));

        utilisateurService.desactiverCompte(administrateur.getId());

        assertThat(administrateur.getStatutActif()).isFalse();
        verify(refreshTokenService).revoquerTous(administrateur);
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

    @Test
    void creerAvecMotDePasseGenere_devraitRefuser_siAucunEmail() {
        Utilisateur sansEmail = utilisateur(Role.ENSEIGNANT);
        sansEmail.setEmail(null);

        assertThatThrownBy(() -> utilisateurService.creerAvecMotDePasseGenere(sansEmail))
                .isInstanceOf(RegleGestionException.class);
        verifyNoInteractions(emailGateway);
    }

    @Test
    void creerAvecMotDePasseGenere_devraitRefuser_siLoginDejaUtilise() {
        Utilisateur utilisateur = utilisateur(Role.ENSEIGNANT);
        utilisateur.setEmail("compte.test@test.fr");
        when(utilisateurRepository.existsByLogin(utilisateur.getLogin())).thenReturn(true);

        assertThatThrownBy(() -> utilisateurService.creerAvecMotDePasseGenere(utilisateur))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(emailGateway);
        verify(utilisateurRepository, never()).save(any());
    }

    /** Doit échouer AVANT tout envoi d'e-mail - sinon un compte qui ne sera jamais créé reçoit des identifiants. */
    @Test
    void creerAvecMotDePasseGenere_devraitRefuser_siEmailDejaUtilise() {
        Utilisateur utilisateur = utilisateur(Role.ENSEIGNANT);
        utilisateur.setEmail("deja.utilise@test.fr");
        when(utilisateurRepository.existsByLogin(utilisateur.getLogin())).thenReturn(false);
        when(utilisateurRepository.findByEmail(utilisateur.getEmail())).thenReturn(Optional.of(new Utilisateur()));

        assertThatThrownBy(() -> utilisateurService.creerAvecMotDePasseGenere(utilisateur))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà utilisée");
        verifyNoInteractions(emailGateway);
    }

    @Test
    void creerAvecMotDePasseGenere_devraitRefuser_siRoleSuperAdmin() {
        Utilisateur superAdmin = utilisateur(Role.SUPER_ADMIN);
        superAdmin.setEmail("super@test.fr");

        assertThatThrownBy(() -> utilisateurService.creerAvecMotDePasseGenere(superAdmin))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(emailGateway);
    }

    @Test
    void creerAvecMotDePasseGenere_devraitHacherUnMotDePasseGenere_leMarquerAChanger_etLenvoyerParEmail() {
        Utilisateur utilisateur = utilisateur(Role.ENSEIGNANT);
        utilisateur.setEmail("compte.test@test.fr");
        when(utilisateurRepository.existsByLogin(utilisateur.getLogin())).thenReturn(false);
        when(utilisateurRepository.findByEmail(utilisateur.getEmail())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(utilisateurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailGateway.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        when(reinitialisationMotDePasseService.creerLienActivation(any()))
                .thenReturn("http://localhost:4200/#/authentication/reset?token=jeton&activation=1");
        ArgumentCaptor<String> motDePasseHache = ArgumentCaptor.forClass(String.class);

        Utilisateur cree = utilisateurService.creerAvecMotDePasseGenere(utilisateur);

        assertThat(cree.getMotDePasseHash()).isEqualTo("hash");
        assertThat(cree.isMotDePasseAChanger()).isTrue();
        assertThat(cree.getDateCreation()).isNotNull();

        ArgumentCaptor<String> contenuEmail = ArgumentCaptor.forClass(String.class);
        verify(emailGateway).envoyer(eq("compte.test@test.fr"), anyString(), contenuEmail.capture());
        // Étape 7 : l'e-mail donne l'identifiant et un lien d'activation, jamais le mot de passe.
        verify(passwordEncoder).encode(motDePasseHache.capture());
        assertThat(contenuEmail.getValue()).contains(utilisateur.getLogin())
                .contains("token=jeton&activation=1")
                .doesNotContain(motDePasseHache.getValue())
                .doesNotContain("Mot de passe provisoire");
    }

    @Test
    void restaurer_devraitRendreLeCompteDeNouveauVisible() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        Utilisateur compte = utilisateur(Role.ENSEIGNANT);
        compte.setEtablissementId(etablissementId);
        when(utilisateurRepository.restaurer(compte.getId(), etablissementId)).thenReturn(1);
        when(utilisateurRepository.findById(compte.getId())).thenReturn(Optional.of(compte));

        Utilisateur restaure = utilisateurService.restaurer(compte.getId());

        assertThat(restaure.getId()).isEqualTo(compte.getId());
    }

    @Test
    void restaurer_devraitEchouer_siAucunCompteNAEteModifie() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(utilisateurRepository.restaurer(id, etablissementId)).thenReturn(0);

        assertThatThrownBy(() -> utilisateurService.restaurer(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
