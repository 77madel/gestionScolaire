package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.PeriodeServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Deux périodes d'une même année ne se chevauchent pas, sauf si l'établissement l'autorise. */
@ExtendWith(MockitoExtension.class)
class PeriodeChevauchementTest {

    @Mock
    private PeriodeRepository periodeRepository;

    @Mock
    private SecurityService securityService;

    @Mock
    private EtablissementRepository etablissementRepository;

    @InjectMocks
    private PeriodeServiceImpl service;

    private final UUID etablissementId = UUID.randomUUID();
    private final Etablissement etablissement = Etablissement.builder().id(etablissementId).build();

    private final AnneeScolaire annee = AnneeScolaire.builder().id(UUID.randomUUID()).statut(StatutAnneeScolaire.ACTIVE)
            .dateDebut(LocalDate.of(2026, 10, 1)).dateFin(LocalDate.of(2027, 6, 30)).build();

    private final Periode trimestre1 = Periode.builder().id(UUID.randomUUID()).libelle("Trimestre 1").anneeScolaire(annee)
            .dateDebut(LocalDate.of(2026, 10, 1)).dateFin(LocalDate.of(2026, 12, 31))
            .dateLimiteSaisieNotes(LocalDate.of(2027, 1, 10)).build();

    @BeforeEach
    void contexte() {
        TenantContext.set(etablissementId);
        lenient().when(etablissementRepository.findById(etablissementId)).thenReturn(Optional.of(etablissement));
        lenient().when(periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId())).thenReturn(List.of(trimestre1));
        lenient().when(periodeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void nettoyer() {
        TenantContext.clear();
    }

    private Periode periode(LocalDate debut, LocalDate fin) {
        return Periode.builder().libelle("Nouvelle").anneeScolaire(annee).dateDebut(debut).dateFin(fin)
                .dateLimiteSaisieNotes(fin).build();
    }

    @Test
    void unePeriodeQuiChevaucheUneAutreEstRefusee() {
        assertThatThrownBy(() -> service.create(periode(LocalDate.of(2026, 11, 1), LocalDate.of(2027, 2, 1))))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("chevauche « Trimestre 1 »")
                .hasMessageContaining("01/10/2026 au 31/12/2026");
    }

    @Test
    void unePeriodeQuiCommenceLeLendemainEstAcceptee() {
        assertThatCode(() -> service.create(periode(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31))))
                .doesNotThrowAnyException();
    }

    @Test
    void modifierUnePeriodeNeLaCompareJamaisAElleMeme() {
        when(periodeRepository.findById(trimestre1.getId())).thenReturn(Optional.of(trimestre1));
        Periode modifiee = periode(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 20));
        assertThatCode(() -> service.update(trimestre1.getId(), modifiee)).doesNotThrowAnyException();
    }

    @Test
    void leChevauchementEstAccepteSiLEtablissementLAutorise() {
        etablissement.setPeriodesChevauchementAutorise(true);
        assertThatCode(() -> service.create(periode(LocalDate.of(2026, 11, 1), LocalDate.of(2027, 2, 1))))
                .doesNotThrowAnyException();
    }
}
