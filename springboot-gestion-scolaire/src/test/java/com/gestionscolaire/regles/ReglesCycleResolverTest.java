package com.gestionscolaire.regles;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("etape-2")
class ReglesCycleResolverTest {

    private final ReglesCycleResolver resolver = new ReglesCycleResolver(List.of(
            new ReglesFondamental1(), new ReglesFondamental2(), new ReglesSecondaire(), new ReglesUniversite()));

    private static Classe classe(String nom, Cycle cycle) {
        return Classe.builder().nom(nom).niveau(Niveau.builder().libelle(nom).cycle(cycle).build()).build();
    }

    @Test
    void classeDe7eDansGroupeScolaireUtiliseReglesFondamental2() {
        assertThat(resolver.pour(classe("7e A", Cycle.FONDAMENTAL_2))).isInstanceOf(ReglesFondamental2.class);
    }

    @Test
    void classeDe10eDuMemeGroupeUtiliseReglesSecondaire() {
        assertThat(resolver.pour(classe("10e A", Cycle.SECONDAIRE))).isInstanceOf(ReglesSecondaire.class);
    }

    @Test
    void chaqueCycleADesRegles() {
        for (Cycle c : Cycle.values()) {
            assertThatCode(() -> resolver.pour(c)).doesNotThrowAnyException();
            assertThat(resolver.pour(c).cycle()).isEqualTo(c);
        }
    }

    @Test
    void refuseDeDemarrerSiUnCycleNAPasDeRegles() {
        assertThatThrownBy(() -> new ReglesCycleResolver(List.of(new ReglesSecondaire())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Aucune implémentation");
    }

    @Test
    void refuseDeuxImplementationsPourLeMemeCycle() {
        assertThatThrownBy(() -> new ReglesCycleResolver(List.of(new ReglesSecondaire(), new ReglesSecondaire(),
                new ReglesFondamental1(), new ReglesFondamental2(), new ReglesUniversite())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void premierCycleDuFondamentalNoteSur10EtLesAutresSur20() {
        assertThat(resolver.pour(Cycle.FONDAMENTAL_1).bareme().noteMax()).isEqualByComparingTo("10");
        assertThat(resolver.pour(Cycle.FONDAMENTAL_2).bareme().noteMax()).isEqualByComparingTo("20");
        assertThat(resolver.pour(Cycle.SECONDAIRE).bareme().accepte(new BigDecimal("20"))).isTrue();
        assertThat(resolver.pour(Cycle.FONDAMENTAL_1).bareme().accepte(new BigDecimal("11"))).isFalse();
    }

    @Test
    void lUniversiteParleDEtudiantsEtDeCarteDEtudiant() {
        ReglesCycle universite = resolver.pour(Cycle.UNIVERSITE);
        assertThat(universite.libelles().eleve()).isEqualTo("étudiant");
        assertThat(universite.modeleCarte()).isEqualTo(ModeleCarte.ETUDIANT);
        assertThat(resolver.pour(Cycle.SECONDAIRE).modeleCarte()).isEqualTo(ModeleCarte.LYCEEN);
        assertThat(resolver.pour(Cycle.FONDAMENTAL_2).modeleCarte()).isEqualTo(ModeleCarte.SCOLAIRE_FONDAMENTAL);
    }

    @Test
    void unGroupeScolaireParleDElevesEtUneUniversiteDEtudiants() {
        assertThat(resolver.libellesDe(ProfilEtablissement.FONDAMENTAL_SECONDAIRE).eleve()).isEqualTo("élève");
        assertThat(resolver.libellesDe(ProfilEtablissement.UNIVERSITE).eleve()).isEqualTo("étudiant");
    }
}
