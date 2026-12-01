package com.gestionscolaire.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.LettreAvertissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.LettreAvertissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.impl.LettreAvertissementServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Vérifie la fusion du modèle de lettre d'avertissement et son archivage - cf. ABS-08. */
@ExtendWith(MockitoExtension.class)
class LettreAvertissementServiceImplTest {

    @Mock
    private LettreAvertissementRepository lettreAvertissementRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private AbsenceService absenceService;

    @Mock
    private com.gestionscolaire.storage.StorageService storageService;

    @InjectMocks
    private LettreAvertissementServiceImpl lettreAvertissementService;

    @Test
    void genererApercu_devraitRemplacerLesPlaceholdersDuModeleParDefaut() {
        UUID eleveId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(eleveId).nom("Koné").prenom("Awa").build();
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));

        LocalDate debut = LocalDate.of(2026, 3, 1);
        LocalDate fin = LocalDate.of(2026, 3, 31);
        LigneRecapitulatifAssiduite recap = new LigneRecapitulatifAssiduite(
                eleveId, "E001", "Koné", "Awa", 0, 4, 0, 1, 80.0, true, false);
        when(absenceService.genererRecapitulatifEleve(eleveId, debut, fin)).thenReturn(recap);

        String apercu = lettreAvertissementService.genererApercu(eleveId, debut, fin);

        assertThat(apercu)
                .contains("Awa Koné")
                .contains("4 fois")
                .contains("1 fois")
                .contains(debut.toString())
                .contains(fin.toString())
                .doesNotContain("{");
    }

    @Test
    void generer_devraitArchiverLaLettreEtStockerLePdf() {
        UUID eleveId = UUID.randomUUID();
        UUID saisiParId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(eleveId).nom("Koné").prenom("Awa").build();
        Utilisateur saisiPar = new Utilisateur();
        LocalDate debut = LocalDate.of(2026, 3, 1);
        LocalDate fin = LocalDate.of(2026, 3, 31);

        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));
        when(utilisateurRepository.findById(saisiParId)).thenReturn(Optional.of(saisiPar));
        LigneRecapitulatifAssiduite recap = new LigneRecapitulatifAssiduite(
                eleveId, "E001", "Koné", "Awa", 0, 4, 0, 1, 80.0, true, false);
        when(absenceService.genererRecapitulatifEleve(eleveId, debut, fin)).thenReturn(recap);
        when(storageService.sauvegarder(eq("lettres-avertissement"), anyString(), any()))
                .thenReturn("lettres-avertissement/xyz.pdf");
        when(lettreAvertissementRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LettreAvertissement lettre = lettreAvertissementService.generer(eleveId, debut, fin, "Texte final édité", saisiParId);

        assertThat(lettre.getContenu()).isEqualTo("Texte final édité");
        assertThat(lettre.getAbsencesNonJustifiees()).isEqualTo(4);
        assertThat(lettre.getRetardsNonJustifies()).isEqualTo(1);
        assertThat(lettre.getCheminPdf()).isEqualTo("lettres-avertissement/xyz.pdf");
        assertThat(lettre.getEleve()).isEqualTo(eleve);
        assertThat(lettre.getSaisiPar()).isEqualTo(saisiPar);
    }
}
