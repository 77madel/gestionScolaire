package com.gestionscolaire.service;

import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.service.impl.AbsenceServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** La note de conduite ne compte que les absences non justifiées : un retard n'est pas pénalisé comme une absence. */
@ExtendWith(MockitoExtension.class)
class AbsenceConduiteTest {

    @Mock
    private AbsenceRepository absenceRepository;

    @InjectMocks
    private AbsenceServiceImpl service;

    @Test
    void lesRetardsNeSontPasComptesCommeDesAbsences() {
        UUID eleveId = UUID.randomUUID();
        LocalDate debut = LocalDate.of(2026, 10, 1);
        LocalDate fin = LocalDate.of(2026, 12, 31);
        // 1 absence + 1 retard non justifiés : seule l'absence doit compter.
        when(absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin)).thenReturn(1L);

        assertThat(service.compterNonJustifiees(eleveId, debut, fin)).isEqualTo(1L);
    }
}
