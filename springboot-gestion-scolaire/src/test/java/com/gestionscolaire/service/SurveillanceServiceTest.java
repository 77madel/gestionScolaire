package com.gestionscolaire.service;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.backup.ExecutionSauvegarde;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SurveillanceServiceTest {

    private final BackupService sauvegardes = mock(BackupService.class);
    private final EmailGateway courriel = mock(EmailGateway.class);
    private final SurveillanceService surveillance = new SurveillanceService(sauvegardes, mock(UtilisateurRepository.class), courriel);

    @BeforeEach
    void regler() {
        ReflectionTestUtils.setField(surveillance, "emails", "alerte@exemple.test");
        ReflectionTestUtils.setField(surveillance, "disqueLibreMin", 0);
        ReflectionTestUtils.setField(surveillance, "storageDir", "./dossier-absent/fichiers");
        when(courriel.envoyer(any(), any(), any())).thenReturn(true);
        sauvegarde(1, true);
    }

    @Test
    void rienNePartQuandToutVaBien() {
        surveillance.verifier();
        verify(courriel, never()).envoyer(any(), any(), any());
    }

    @Test
    void uneSauvegardeEchoueePrevientUneFoisParJour() {
        sauvegarde(1, false);
        surveillance.verifier();
        surveillance.verifier();
        verify(courriel, times(1)).envoyer(any(), contains("Sauvegarde"), contains("a échoué : disque"));
        // Réussie puis de nouveau en échec : c'est un autre problème.
        sauvegarde(0, true);
        surveillance.verifier();
        sauvegarde(0, false);
        surveillance.verifier();
        verify(courriel, times(2)).envoyer(any(), any(), any());
    }

    @Test
    void uneSauvegardeManqueePrevientSaufJusteApresLeDemarrage() {
        sauvegarde(48, true);
        surveillance.verifier();
        verify(courriel, never()).envoyer(any(), any(), any());
        ReflectionTestUtils.setField(surveillance, "demarrage", LocalDateTime.now().minusDays(3));
        surveillance.verifier();
        verify(courriel).envoyer(any(), any(), contains("La dernière sauvegarde date du"));
    }

    @Test
    void unDisquePresquePleinPrevientEtUnEnvoiManqueEstRetente() {
        ReflectionTestUtils.setField(surveillance, "disqueLibreMin", 101);
        when(courriel.envoyer(any(), any(), any())).thenReturn(false, true);
        surveillance.verifier();
        surveillance.verifier();
        surveillance.verifier();
        verify(courriel, times(2)).envoyer(any(), contains("disque"), contains("Mo sur le disque"));
    }

    private void sauvegarde(int heures, boolean reussie) {
        LocalDateTime debut = LocalDateTime.now().minusHours(heures);
        when(sauvegardes.derniere(ExecutionSauvegarde.Type.SAUVEGARDE))
                .thenReturn(Optional.of(new ExecutionSauvegarde(ExecutionSauvegarde.Type.SAUVEGARDE, debut, debut, reussie, "disque")));
    }
}
