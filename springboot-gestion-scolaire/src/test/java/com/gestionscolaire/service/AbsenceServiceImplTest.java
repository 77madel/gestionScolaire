package com.gestionscolaire.service;

import com.gestionscolaire.absences.CoursPrevus;
import com.gestionscolaire.absences.MessagesAbsenceService;
import com.gestionscolaire.absences.SeuilsAbsenceService;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.service.impl.AbsenceServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Vérifie le calcul du taux d'assiduité (cf. ABS-09) et la notification automatique des tuteurs (cf. ABS-06). */
@ExtendWith(MockitoExtension.class)
class AbsenceServiceImplTest {

    @Mock
    private AbsenceRepository absenceRepository;

    @Mock
    private MessagesAbsenceService messages;

    @Mock
    private SeuilsAbsenceService seuils;

    @Mock
    private AuteurCourant auteur;

    @Mock
    private CoursPrevus coursPrevus;

    @Mock
    private NotificationInterneService notificationInterneService;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @InjectMocks
    private AbsenceServiceImpl absenceService;

    @Test
    void tauxAssiduite_devraitEtre100PourCent_siAucuneAbsenceNonJustifiee() {
        UUID eleveId = UUID.randomUUID();
        when(absenceRepository.countByEleveIdAndStatutJustificationNot(eq(eleveId), eq(StatutJustification.JUSTIFIE)))
                .thenReturn(0L);

        double taux = absenceService.tauxAssiduite(eleveId, 20);

        assertThat(taux).isEqualTo(100.0);
    }

    @Test
    void tauxAssiduite_devraitBaisser_avecDesAbsencesNonJustifiees() {
        UUID eleveId = UUID.randomUUID();
        when(absenceRepository.countByEleveIdAndStatutJustificationNot(eq(eleveId), eq(StatutJustification.JUSTIFIE)))
                .thenReturn(2L);

        double taux = absenceService.tauxAssiduite(eleveId, 20);

        // 2 absences non justifiées sur 20 créneaux -> 90% de présence
        assertThat(taux).isEqualTo(90.0);
    }

    @Test
    void tauxAssiduite_devraitEtre100PourCent_siAucunCreneauSurLaPeriode() {
        UUID eleveId = UUID.randomUUID();

        double taux = absenceService.tauxAssiduite(eleveId, 0);

        assertThat(taux).isEqualTo(100.0);
    }

    @Test
    void enregistrer_prepareLeMessageAuxFamilles_auLieuDeLEnvoyerToutDeSuite() {
        Eleve eleve = Eleve.builder().nom("Dupont").prenom("Léa").build();
        Absence absence = new Absence();
        absence.setEleve(eleve);
        absence.setDate(LocalDate.of(2026, 3, 10));
        absence.setType(TypeAbsence.ABSENCE);
        when(absenceRepository.save(any())).thenReturn(absence);

        absenceService.enregistrer(absence);

        verify(messages).suivre(eleve, absence.getDate());
        verify(seuils).verifier(List.of(eleve));
    }

    @Test
    void genererRecapitulatifEleve_devraitAgregerLesCompteursEtSignalerLAlerteSelonLeSeuilParDefaut() {
        UUID eleveId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(eleveId).matricule("E001").nom("Durand").prenom("Awa").build();
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));

        LocalDate debut = LocalDate.of(2026, 3, 1);
        LocalDate fin = LocalDate.of(2026, 3, 31);
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(2L);
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(1L);
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationAndDateBetween(
                eleveId, TypeAbsence.RETARD, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(0L);
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.RETARD, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(3L);

        LigneRecapitulatifAssiduite ligne = absenceService.genererRecapitulatifEleve(eleveId, debut, fin);

        assertThat(ligne.absencesJustifiees()).isEqualTo(2L);
        assertThat(ligne.absencesNonJustifiees()).isEqualTo(1L);
        assertThat(ligne.retardsJustifies()).isEqualTo(0L);
        assertThat(ligne.retardsNonJustifies()).isEqualTo(3L);
        // Pas de classe/EDT connue dans ce test -> aucun créneau programmé -> 100% par convention.
        assertThat(ligne.tauxAssiduite()).isEqualTo(100.0);
        // Seuil par défaut (établissement absent) = 3 : 1 absence non justifiée ne déclenche pas l'alerte, 3 retards oui.
        assertThat(ligne.alerteAbsences()).isFalse();
        assertThat(ligne.alerteRetards()).isTrue();
    }
}
