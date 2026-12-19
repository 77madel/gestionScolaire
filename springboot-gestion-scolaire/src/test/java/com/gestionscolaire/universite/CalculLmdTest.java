package com.gestionscolaire.universite;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.regles.ModeleCarte;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.universite.model.ParametresLmd;
import com.gestionscolaire.universite.model.RegleRattrapage;
import com.gestionscolaire.universite.service.CalculLmd;
import com.gestionscolaire.universite.service.CalculLmd.DecisionLmd;
import com.gestionscolaire.universite.service.CalculLmd.EcueCalcul;
import com.gestionscolaire.universite.service.CalculLmd.ResultatSemestre;
import com.gestionscolaire.universite.service.CalculLmd.UeCalcul;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Étape 8 : règles LMD (compensation, rattrapage, capitalisation, passage avec dette de crédits). */
@Tag("etape-8")
class CalculLmdTest {

    private final ParametresLmd parDefaut = ParametresLmd.parDefaut(UUID.randomUUID());

    private static BigDecimal n(String valeur) {
        return valeur == null ? null : new BigDecimal(valeur);
    }

    private static UeCalcul ue(String code, int credits, String normale, String rattrapage) {
        return new UeCalcul(UUID.randomUUID(), code, code, credits,
                List.of(new EcueCalcul(UUID.randomUUID(), "ECUE " + code, BigDecimal.ONE, n(normale), n(rattrapage))), null);
    }

    @Test
    void compensationEntreUeDuMemeSemestre() {
        // UE1 8/20 (6 crédits), UE2 13/20 (6 crédits) => moyenne 10,5 => semestre validé, 12 crédits.
        ResultatSemestre r = CalculLmd.semestre(List.of(ue("UE1", 6, "8", null), ue("UE2", 6, "13", null)), parDefaut);
        assertThat(r.moyenne()).isEqualByComparingTo("10.50");
        assertThat(r.valide()).isTrue();
        assertThat(r.parCompensation()).isTrue();
        assertThat(r.creditsAcquis()).isEqualTo(12);
        assertThat(r.rattrapageOuvert()).isFalse();
        assertThat(r.ues().get(0).acquise()).isFalse();
        assertThat(r.ues().get(0).parCompensation()).isTrue();
    }

    @Test
    void sansCompensationLUeSousLeSeuilVaAuRattrapage() {
        ParametresLmd sansCompensation = ParametresLmd.builder().compensation(false).build();
        ResultatSemestre r = CalculLmd.semestre(List.of(ue("UE1", 6, "8", null), ue("UE2", 6, "13", null)), sansCompensation);
        assertThat(r.valide()).isFalse();
        assertThat(r.creditsAcquis()).isEqualTo(6);
        assertThat(r.rattrapageOuvert()).isTrue();
        assertThat(r.uesARattraper()).containsExactly("UE1");
    }

    @Test
    void auRattrapageLaMeilleureNoteEstRetenueParDefautOuLaNoteDeRattrapageSiReglee() {
        List<UeCalcul> ues = List.of(ue("UE1", 6, "8", "7"), ue("UE2", 6, "6", "12"));
        ResultatSemestre meilleure = CalculLmd.semestre(ues, parDefaut);
        assertThat(meilleure.ues().get(0).moyenne()).isEqualByComparingTo("8");
        assertThat(meilleure.ues().get(1).moyenne()).isEqualByComparingTo("12");
        assertThat(meilleure.moyenne()).isEqualByComparingTo("10");
        assertThat(meilleure.valide()).isTrue();
        // Le rattrapage était bien ouvert après la session normale (moyenne 7).
        assertThat(meilleure.rattrapageOuvert()).isTrue();

        ParametresLmd remplace = ParametresLmd.builder().regleRattrapage(RegleRattrapage.NOTE_RATTRAPAGE).build();
        ResultatSemestre r = CalculLmd.semestre(ues, remplace);
        assertThat(r.ues().get(0).moyenne()).isEqualByComparingTo("7");
        assertThat(r.moyenne()).isEqualByComparingTo("9.50");
        assertThat(r.valide()).isFalse();
    }

    @Test
    void uneUeAcquiseUneAnneePrecedenteEstCapitalisee() {
        UeCalcul capitalisee = new UeCalcul(UUID.randomUUID(), "UE1", "UE1", 6,
                List.of(new EcueCalcul(UUID.randomUUID(), "Algo", BigDecimal.ONE, null, null)), new BigDecimal("12.00"));
        ResultatSemestre r = CalculLmd.semestre(List.of(capitalisee, ue("UE2", 6, "11", null)), parDefaut);
        assertThat(r.complet()).isTrue();
        assertThat(r.ues().get(0).capitalisee()).isTrue();
        assertThat(r.creditsAcquis()).isEqualTo(12);
    }

    @Test
    void uneUeIncompleteLaisseLeSemestreEnAttente() {
        ResultatSemestre r = CalculLmd.semestre(List.of(ue("UE1", 6, "15", null), ue("UE2", 6, null, null)), parDefaut);
        assertThat(r.complet()).isFalse();
        assertThat(r.moyenne()).isNull();
        assertThat(r.valide()).isFalse();
        assertThat(r.creditsAcquis()).isEqualTo(6);
        assertThat(r.rattrapageOuvert()).isFalse();
        assertThat(CalculLmd.decisionAnnuelle(List.of(r), parDefaut)).isEqualTo(DecisionLmd.EN_ATTENTE);
    }

    @Test
    void passageConditionnelAvecDetteDeCreditsParametrable() {
        ResultatSemestre s1 = CalculLmd.semestre(List.of(ue("UE1", 30, "12", null)), parDefaut);
        ResultatSemestre s2Valide = CalculLmd.semestre(List.of(ue("UE2", 18, "11", null), ue("UE3", 12, "10", null)), parDefaut);
        ParametresLmd sansCompensation = ParametresLmd.builder().compensation(false).build();
        ResultatSemestre s2Dette12 = CalculLmd.semestre(List.of(ue("UE2", 18, "11", null), ue("UE3", 12, "4", null)), sansCompensation);
        ResultatSemestre s2Dette30 = CalculLmd.semestre(List.of(ue("UE2", 30, "4", null)), parDefaut);

        assertThat(CalculLmd.decisionAnnuelle(List.of(s1, s2Valide), parDefaut)).isEqualTo(DecisionLmd.ADMIS);
        assertThat(CalculLmd.decisionAnnuelle(List.of(s1, s2Dette12), parDefaut)).isEqualTo(DecisionLmd.ADMIS_CONDITIONNEL);
        assertThat(CalculLmd.decisionAnnuelle(List.of(s1, s2Dette30), parDefaut)).isEqualTo(DecisionLmd.AJOURNE);
        ParametresLmd sansDette = ParametresLmd.builder().detteCreditsMax(0).build();
        assertThat(CalculLmd.decisionAnnuelle(List.of(s1, s2Dette12), sansDette)).isEqualTo(DecisionLmd.AJOURNE);
    }

    @Test
    void S3_carteEtudiantEtNonCarteDeLycee() {
        assertThat(ReglesCycleResolver.parDefaut().pour(Cycle.UNIVERSITE).modeleCarte()).isEqualTo(ModeleCarte.ETUDIANT);
    }
}
