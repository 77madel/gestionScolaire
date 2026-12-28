package com.gestionscolaire.service;

import com.gestionscolaire.security.Empreinte;
import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.exception.LienExpireException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.TokenReinitialisationMotDePasse;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.RefreshTokenRepository;
import com.gestionscolaire.repository.TokenReinitialisationMotDePasseRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.impl.ReinitialisationMotDePasseServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * demander() ne doit jamais révéler si un identifiant existe (anti-énumération) - cf. plan
 * "Mot de passe oublié". reinitialiser() doit être le seul chemin qui échoue bruyamment, et
 * uniquement sur l'état du jeton lui-même (introuvable/utilisé/expiré).
 */
@ExtendWith(MockitoExtension.class)
class ReinitialisationMotDePasseServiceImplTest {

    @Mock
    private TokenReinitialisationMotDePasseRepository tokenRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailGateway emailGateway;

    @Mock
    private ObjectProvider<ExtensionSecurite> extensionSecurite;
    @InjectMocks
    private ReinitialisationMotDePasseServiceImpl service;

    @BeforeEach
    void configurerProprietes() {
        ReflectionTestUtils.setField(service, "frontendUrl", "http://localhost:4200");
        ReflectionTestUtils.setField(service, "expirationMinutes", 30L);
        ReflectionTestUtils.setField(service, "activationExpirationHeures", 48L);
    }

    private Utilisateur utilisateur() {
        Utilisateur u = new Utilisateur();
        u.setId(UUID.randomUUID());
        u.setLogin("compte.test");
        u.setNom("Dupont");
        u.setPrenom("Jean");
        u.setEmail("compte.test@test.fr");
        u.setEtablissementId(UUID.randomUUID());
        return u;
    }

    @Test
    void demander_neDoitRienFaire_siIdentifiantInconnu() {
        when(utilisateurRepository.findByLogin("inconnu")).thenReturn(Optional.empty());
        when(utilisateurRepository.findByEmail("inconnu")).thenReturn(Optional.empty());

        service.demander("inconnu");

        verifyNoInteractions(emailGateway, tokenRepository);
    }

    @Test
    void demander_neDoitRienFaire_siCompteSansEmail() {
        Utilisateur u = utilisateur();
        u.setEmail(null);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        service.demander("compte.test");

        verifyNoInteractions(emailGateway, tokenRepository);
    }

    @Test
    void demander_devraitResoudreParEmail_siLeLoginNeCorrespondPasMaisLEmailOui() {
        Utilisateur u = utilisateur();
        when(utilisateurRepository.findByLogin("compte.test@test.fr")).thenReturn(Optional.empty());
        when(utilisateurRepository.findByEmail("compte.test@test.fr")).thenReturn(Optional.of(u));
        when(tokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailGateway.envoyer(anyString(), anyString(), anyString())).thenReturn(true);

        service.demander("compte.test@test.fr");

        verify(emailGateway).envoyer(eq("compte.test@test.fr"), anyString(), anyString());
    }

    @Test
    void demander_devraitEnregistrerUnJetonEtEnvoyerUnLienVersLeFrontend() {
        Utilisateur u = utilisateur();
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));
        ArgumentCaptor<TokenReinitialisationMotDePasse> tokenCaptor = ArgumentCaptor.forClass(TokenReinitialisationMotDePasse.class);
        when(tokenRepository.save(tokenCaptor.capture())).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<String> contenuEmail = ArgumentCaptor.forClass(String.class);
        when(emailGateway.envoyer(anyString(), anyString(), contenuEmail.capture())).thenReturn(true);

        service.demander("compte.test");

        TokenReinitialisationMotDePasse tokenEnregistre = tokenCaptor.getValue();
        assertThat(tokenEnregistre.getUtilisateur()).isEqualTo(u);
        assertThat(tokenEnregistre.getUtilise()).isFalse();
        assertThat(tokenEnregistre.getEtablissementId()).isEqualTo(u.getEtablissementId());
        // Le "#" est obligatoire : le frontend utilise HashLocationStrategy (cf. app.config.ts).
        String envoye = contenuEmail.getValue().replaceAll("(?s).*http://localhost:4200/#/authentication/reset\\?token=(\\S+).*", "$1");
        assertThat(tokenEnregistre.getToken()).isEqualTo(Empreinte.de(envoye)).isNotEqualTo(envoye);
    }

    @Test
    void demander_neRemplitPasLaBoiteDUnAutre() {
        Utilisateur u = utilisateur();
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));
        when(tokenRepository.countByUtilisateurIdAndDateCreationAfter(eq(u.getId()), any())).thenReturn(3L);

        service.demander("compte.test");

        verifyNoInteractions(emailGateway);
    }

    @Test
    void reinitialiser_devraitEchouer_siJetonIntrouvable() {
        when(tokenRepository.findByToken(Empreinte.de("inconnu"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reinitialiser("inconnu", "nouveauMotDePasse123"))
                .isInstanceOf(RegleGestionException.class);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void reinitialiser_devraitEchouer_siJetonDejaUtilise() {
        TokenReinitialisationMotDePasse token = TokenReinitialisationMotDePasse.builder()
                .token("abc").utilise(true).dateExpiration(LocalDateTime.now().plusMinutes(10)).build();
        when(tokenRepository.findByToken(Empreinte.de("abc"))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.reinitialiser("abc", "nouveauMotDePasse123"))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà été utilisé");
    }

    @Test
    void reinitialiser_devraitEchouer_siJetonExpire() {
        TokenReinitialisationMotDePasse token = TokenReinitialisationMotDePasse.builder()
                .token("abc").utilise(false).dateExpiration(LocalDateTime.now().minusMinutes(1)).build();
        when(tokenRepository.findByToken(Empreinte.de("abc"))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.reinitialiser("abc", "nouveauMotDePasse123"))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("expiré");
    }

    @Test
    void reinitialiser_devraitChangerLeMotDePasse_marquerLeJetonUtilise_etRevoquerLesSessions() {
        Utilisateur u = utilisateur();
        u.setTentativesEchoueesConnexion(3);
        u.setVerrouilleJusqua(LocalDateTime.now().plusMinutes(10));
        TokenReinitialisationMotDePasse token = TokenReinitialisationMotDePasse.builder()
                .token("abc").utilise(false).dateExpiration(LocalDateTime.now().plusMinutes(10)).utilisateur(u).build();
        when(tokenRepository.findByToken(Empreinte.de("abc"))).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("nouveauMotDePasse123")).thenReturn("hash");

        service.reinitialiser("abc", "nouveauMotDePasse123");

        assertThat(u.getMotDePasseHash()).isEqualTo("hash");
        assertThat(u.isMotDePasseAChanger()).isFalse();
        assertThat(u.getTentativesEchoueesConnexion()).isZero();
        assertThat(u.getVerrouilleJusqua()).isNull();
        assertThat(token.getUtilise()).isTrue();
        verify(refreshTokenRepository).deleteByUtilisateurId(u.getId());
    }

    /** Étape 7 : lien d'activation à la création du compte, 48 h, même jeton que la réinitialisation. */
    @Test
    @Tag("etape-7")
    void creerLienActivation_devraitEnregistrerUnJetonDe48hEtRenvoyerLeLienDeLaPageReset() {
        Utilisateur u = utilisateur();
        ArgumentCaptor<TokenReinitialisationMotDePasse> jeton = ArgumentCaptor.forClass(TokenReinitialisationMotDePasse.class);
        when(tokenRepository.save(jeton.capture())).thenAnswer(inv -> inv.getArgument(0));

        String lien = service.creerLienActivation(u);

        TokenReinitialisationMotDePasse enregistre = jeton.getValue();
        assertThat(lien).matches("http://localhost:4200/#/authentication/reset\\?token=[0-9a-f-]{36}&activation=1");
        assertThat(enregistre.getToken()).isEqualTo(Empreinte.de(lien.replaceAll(".*token=|&.*", "")));
        assertThat(enregistre.getUtilise()).isFalse();
        assertThat(enregistre.getUtilisateur()).isSameAs(u);
        assertThat(enregistre.getEtablissementId()).isEqualTo(u.getEtablissementId());
        assertThat(enregistre.getDateExpiration())
                .isAfter(LocalDateTime.now().plusHours(47))
                .isBefore(LocalDateTime.now().plusHours(49));
        verifyNoInteractions(emailGateway);
    }

    @Test
    @Tag("etape-7")
    void reinitialiser_unLienDejaUtiliseOuExpireEstUnLienPerimeRenvoyeEn410() {
        when(tokenRepository.findByToken(Empreinte.de("utilise"))).thenReturn(Optional.of(TokenReinitialisationMotDePasse.builder()
                .token("utilise").utilise(true).dateExpiration(LocalDateTime.now().plusHours(1)).build()));
        when(tokenRepository.findByToken(Empreinte.de("expire"))).thenReturn(Optional.of(TokenReinitialisationMotDePasse.builder()
                .token("expire").utilise(false).dateExpiration(LocalDateTime.now().minusSeconds(1)).build()));

        assertThatThrownBy(() -> service.reinitialiser("utilise", "nouveauMotDePasse123")).isInstanceOf(LienExpireException.class);
        assertThatThrownBy(() -> service.reinitialiser("expire", "nouveauMotDePasse123")).isInstanceOf(LienExpireException.class);
        // Un jeton inconnu n'a jamais existé : il reste une simple règle de gestion (409).
        when(tokenRepository.findByToken(Empreinte.de("inconnu"))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.reinitialiser("inconnu", "nouveauMotDePasse123"))
                .isInstanceOf(RegleGestionException.class).isNotInstanceOf(LienExpireException.class);
    }
}
