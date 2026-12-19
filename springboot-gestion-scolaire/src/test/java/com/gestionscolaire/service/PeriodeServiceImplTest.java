package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.PeriodeServiceImpl;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** La date limite de saisie des notes peut dépasser la fin de la période, pas l'année scolaire. */
@Tag("etape-7")
@ExtendWith(MockitoExtension.class)
class PeriodeServiceImplTest {

    @Mock
    private PeriodeRepository periodeRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private PeriodeServiceImpl service;

    private final AnneeScolaire annee = AnneeScolaire.builder().statut(StatutAnneeScolaire.ACTIVE)
            .dateDebut(LocalDate.of(2026, 10, 1)).dateFin(LocalDate.of(2027, 6, 30)).build();

    private Periode periode(LocalDate dateLimite) {
        return Periode.builder().anneeScolaire(annee).dateDebut(LocalDate.of(2026, 12, 21))
                .dateFin(LocalDate.of(2026, 12, 27)).dateLimiteSaisieNotes(dateLimite).build();
    }

    @Test
    void uneDateLimiteApresLaFinDePeriodeEstAcceptee() {
        when(periodeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertThatCode(() -> service.create(periode(LocalDate.of(2026, 12, 31)))).doesNotThrowAnyException();
    }

    @Test
    void uneDateLimiteAvantLeDebutOuApresLAnneeEstRefusee() {
        assertThatThrownBy(() -> service.create(periode(LocalDate.of(2026, 12, 20))))
                .isInstanceOf(RegleGestionException.class).hasMessageContaining("précéder le début");
        assertThatThrownBy(() -> service.create(periode(LocalDate.of(2027, 7, 1))))
                .isInstanceOf(RegleGestionException.class).hasMessageContaining("année scolaire");
    }
}
