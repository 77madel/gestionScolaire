package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Protection contre le brute force sur /api/auth/login - cf. GlobalExceptionHandler.handleLocked.
 */
@ExtendWith(MockitoExtension.class)
class TentativeConnexionListenerTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private JournalAuditService journalAuditService;

    @InjectMocks
    private TentativeConnexionListener listener;

    private Utilisateur utilisateur(int tentatives, LocalDateTime verrouilleJusqua) {
        Utilisateur u = new Utilisateur();
        u.setLogin("compte.test");
        u.setTentativesEchoueesConnexion(tentatives);
        u.setVerrouilleJusqua(verrouilleJusqua);
        return u;
    }

    private AuthenticationFailureBadCredentialsEvent evenementEchec(String login) {
        return new AuthenticationFailureBadCredentialsEvent(
                new UsernamePasswordAuthenticationToken(login, "mot-de-passe-incorrect"),
                new BadCredentialsException("mauvais mot de passe"));
    }

    private AuthenticationSuccessEvent evenementSucces(String login) {
        return new AuthenticationSuccessEvent(new UsernamePasswordAuthenticationToken(login, null));
    }

    @Test
    void surEchec_incrementeLeCompteur_sansAtteindreLeSeuil() {
        ReflectionTestUtils.setField(listener, "tentativesMax", 5);
        ReflectionTestUtils.setField(listener, "dureeVerrouillageMinutes", 15L);
        Utilisateur u = utilisateur(2, null);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        listener.surEchec(evenementEchec("compte.test"));

        assertThat(u.getTentativesEchoueesConnexion()).isEqualTo(3);
        assertThat(u.getVerrouilleJusqua()).isNull();
        verify(utilisateurRepository).save(u);
    }

    @Test
    void surEchec_verrouilleEtRemetLeCompteurAZero_auSeuil() {
        ReflectionTestUtils.setField(listener, "tentativesMax", 5);
        ReflectionTestUtils.setField(listener, "dureeVerrouillageMinutes", 15L);
        Utilisateur u = utilisateur(4, null);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        listener.surEchec(evenementEchec("compte.test"));

        assertThat(u.getTentativesEchoueesConnexion()).isEqualTo(0);
        assertThat(u.getVerrouilleJusqua()).isAfter(LocalDateTime.now());
    }

    @Test
    void surEchec_neFaitRienDePlus_siDejaVerrouille() {
        ReflectionTestUtils.setField(listener, "tentativesMax", 5);
        ReflectionTestUtils.setField(listener, "dureeVerrouillageMinutes", 15L);
        LocalDateTime verrouillageActuel = LocalDateTime.now().plusMinutes(10);
        Utilisateur u = utilisateur(0, verrouillageActuel);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        listener.surEchec(evenementEchec("compte.test"));

        assertThat(u.getVerrouilleJusqua()).isEqualTo(verrouillageActuel);
        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void surEchec_neFaitRien_siLeLoginNExistePas() {
        when(utilisateurRepository.findByLogin("inexistant")).thenReturn(Optional.empty());

        listener.surEchec(evenementEchec("inexistant"));

        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void surSucces_remetLeCompteurEtLeVerrouillageAZero() {
        Utilisateur u = utilisateur(3, LocalDateTime.now().minusMinutes(1));
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        listener.surSucces(evenementSucces("compte.test"));

        assertThat(u.getTentativesEchoueesConnexion()).isEqualTo(0);
        assertThat(u.getVerrouilleJusqua()).isNull();
        verify(utilisateurRepository).save(u);
    }

    @Test
    void surSucces_neSauvegardeRien_siRienANettoyer() {
        Utilisateur u = utilisateur(0, null);
        when(utilisateurRepository.findByLogin("compte.test")).thenReturn(Optional.of(u));

        listener.surSucces(evenementSucces("compte.test"));

        verify(utilisateurRepository, never()).save(any());
    }
}
