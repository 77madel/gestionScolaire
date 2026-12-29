package com.gestionscolaire.regles;

import com.gestionscolaire.exception.BaremeHorsCycleException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.Note;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.NoteRepository;
import com.gestionscolaire.repository.ReglageBulletinRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.impl.EvaluationServiceImpl;
import com.gestionscolaire.service.impl.NoteServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Étape 4 : chaque cycle note et calcule à sa façon (1er cycle sur 10, ailleurs sur 20). */
@Tag("etape-4")
class NotationParCycleTest {

    private final ReglesCycleResolver resolver = ReglesCycleResolver.parDefaut();
    private final ReglesCycle fondamental1 = resolver.pour(Cycle.FONDAMENTAL_1);
    private final ReglesCycle fondamental2 = resolver.pour(Cycle.FONDAMENTAL_2);
    private final ReglesCycle secondaire = resolver.pour(Cycle.SECONDAIRE);

    @AfterEach
    void nettoyer() {
        TenantContext.clear();
    }

    private static BigDecimal d(String valeur) {
        return new BigDecimal(valeur);
    }

    private static Classe classe(Cycle cycle) {
        return Classe.builder().nom("A").niveau(Niveau.builder().libelle("N").cycle(cycle).build()).build();
    }

    @Test
    void moyennePondereeParCoefficients() {
        // Maths 14 coef 4, Français 10 coef 2 : (56 + 20) / 6 = 12,67
        assertThat(Moyennes.moyennePonderee(List.of(
                new Moyennes.ValeurPonderee(d("14"), d("4")),
                new Moyennes.ValeurPonderee(d("10"), d("2"))), 2)).contains(d("12.67"));
    }

    @Test
    void eleveSansAucuneNoteNAPasDeMoyenne() {
        assertThat(Moyennes.moyennePonderee(List.of(), 2)).isEmpty();
    }

    @Test
    void rangAvecExAequo() {
        assertThat(Moyennes.rangs(List.of(d("15"), d("12"), d("12"), d("9")))).containsExactly(1, 2, 2, 4);
    }

    @Test
    void uneNoteEstRameneeALEchelleDuCycle() {
        assertThat(fondamental1.normaliser(d("14"), d("20"))).isEqualByComparingTo("7");
        assertThat(fondamental1.normaliser(d("7"), d("10"))).isEqualByComparingTo("7");
        assertThat(fondamental2.normaliser(d("7"), d("10"))).isEqualByComparingTo("14");
        assertThat(secondaire.normaliser(d("15"), d("20"))).isEqualByComparingTo("15");
    }

    @Test
    void lesSeuilsParametresSur20SontConvertisEn1erCycle() {
        assertThat(fondamental1.depuisParametrage(d("10.00"))).isEqualByComparingTo("5.00");
        assertThat(fondamental1.depuisParametrage(d("16.00"))).isEqualByComparingTo("8.00");
        assertThat(secondaire.depuisParametrage(d("10.00"))).isEqualByComparingTo("10.00");
        assertThat(secondaire.depuisParametrage(null)).isNull();
    }

    @Test
    void evaluationSur20RefuseeEn3eAnneeEtAccepteeEn10e() {
        EvaluationRepository evaluationRepository = mock(EvaluationRepository.class);
        when(evaluationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        EvaluationServiceImpl service = new EvaluationServiceImpl(evaluationRepository, mock(SecurityService.class),
                mock(UtilisateurRepository.class), mock(JournalAuditService.class), resolver);

        Evaluation en3e = Evaluation.builder().classe(classe(Cycle.FONDAMENTAL_1)).bareme(d("20")).coefficient(d("1")).build();
        assertThatThrownBy(() -> service.create(en3e))
                .isInstanceOf(BaremeHorsCycleException.class)
                .hasMessage("Dans ce cycle, une évaluation est notée sur 10 au plus.");

        Evaluation sur10En3e = Evaluation.builder().classe(classe(Cycle.FONDAMENTAL_1)).bareme(d("10")).coefficient(d("1")).build();
        assertThatCode(() -> service.create(sur10En3e)).doesNotThrowAnyException();

        Evaluation en10e = Evaluation.builder().classe(classe(Cycle.SECONDAIRE)).bareme(d("20")).coefficient(d("1")).build();
        assertThatCode(() -> service.create(en10e)).doesNotThrowAnyException();
    }

    @Test
    void moyenneDeMatiereSur10En1erCycleEtSur20Ailleurs() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        NoteRepository noteRepository = mock(NoteRepository.class);
        EtablissementRepository etablissementRepository = mock(EtablissementRepository.class);
        when(etablissementRepository.findById(etablissementId)).thenReturn(Optional.empty());
        ReglageBulletinRepository reglages = mock(ReglageBulletinRepository.class);
        when(reglages.de(any())).thenReturn(new com.gestionscolaire.model.ReglageBulletin());
        NoteServiceImpl service = new NoteServiceImpl(noteRepository, etablissementRepository,
                mock(EvaluationRepository.class), reglages, mock(SecurityService.class), resolver);

        UUID eleve = UUID.randomUUID();
        UUID matiere = UUID.randomUUID();
        UUID periode = UUID.randomUUID();

        // 7/10 et 16/20 en 3e année : 7 et 8 sur 10, moyenne 7,50 sur 10.
        Classe troisieme = classe(Cycle.FONDAMENTAL_1);
        when(noteRepository.findByEleveMatierePeriode(eleve, matiere, periode)).thenReturn(List.of(
                note(troisieme, "7", "10"), note(troisieme, "16", "20")));
        assertThat(service.moyenneMatiere(eleve, matiere, periode)).isEqualByComparingTo("7.50");

        // Les mêmes notes en 7e année : 14 et 16 sur 20, moyenne 15,00.
        Classe septieme = classe(Cycle.FONDAMENTAL_2);
        when(noteRepository.findByEleveMatierePeriode(eleve, matiere, periode)).thenReturn(List.of(
                note(septieme, "7", "10"), note(septieme, "16", "20")));
        assertThat(service.moyenneMatiere(eleve, matiere, periode)).isEqualByComparingTo("15.00");
    }

    private static Note note(Classe classe, String valeur, String bareme) {
        Evaluation evaluation = Evaluation.builder().classe(classe).bareme(d(bareme)).coefficient(d("1")).build();
        return Note.builder().evaluation(evaluation).valeur(d(valeur)).build();
    }
}
