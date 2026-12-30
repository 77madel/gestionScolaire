package com.gestionscolaire.service;

import com.gestionscolaire.regles.CreneauxSurPlage;
import com.gestionscolaire.absences.CoursPrevus;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.service.impl.AbsenceServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Signalement : une seule absence sur le trimestre donnait 0 % d'assiduité. */
@ExtendWith(MockitoExtension.class)
class TauxAssiduitePeriodeTest {

    @Mock
    private AbsenceRepository absenceRepository;

    @Mock
    private CreneauEdtRepository creneauEdtRepository;

    @Mock
    private CoursPrevus coursPrevus;

    @InjectMocks
    private AbsenceServiceImpl service;

    @Test
    void uneAbsenceSurUnTrimestreNeDonnePasZeroPourCent() {
        UUID eleveId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        UUID anneeId = UUID.randomUUID();
        // Trimestre passé de 12 semaines (05/10 au 27/12/2025), 5 créneaux par semaine : 60 créneaux.
        LocalDate debut = LocalDate.of(2025, 10, 5);
        LocalDate fin = LocalDate.of(2025, 12, 27);
        List<CreneauEdt> semaine = List.of(JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI, JourSemaine.JEUDI, JourSemaine.VENDREDI)
                .stream().map(j -> { CreneauEdt c = new CreneauEdt(); c.setJourSemaine(j); return c; }).toList();
        when(creneauEdtRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(eq(classeId), eq(anneeId), any())).thenReturn(semaine);
        when(coursPrevus.compter(semaine, debut, fin)).thenReturn(CreneauxSurPlage.compter(semaine, debut, fin));
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(1L);

        // 1 absence sur 60 créneaux : 98,33 %.
        assertThat(service.tauxAssiduiteSurPeriode(eleveId, classeId, anneeId, debut, fin)).isEqualTo(98.33);
    }
}
