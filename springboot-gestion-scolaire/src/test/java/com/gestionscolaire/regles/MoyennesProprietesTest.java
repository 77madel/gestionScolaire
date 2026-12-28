package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import net.jqwik.api.Tag;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Étape 4 : propriétés vérifiées sur des milliers de cas tirés au hasard (jqwik). */
@Tag("etape-4")
class MoyennesProprietesTest {

    private final ReglesCycleResolver resolver = ReglesCycleResolver.parDefaut();

    @Property
    void laMoyenneResteDansLEchelleDuCycle(@ForAll @Size(min = 1, max = 15) List<@IntRange(min = 0, max = 20) Integer> notesSur20,
                                           @ForAll @IntRange(min = 1, max = 8) int coef,
                                           @ForAll Cycle cycle) {
        ReglesCycle regles = resolver.pour(cycle);
        List<Moyennes.ValeurPonderee> valeurs = notesSur20.stream()
                .map(n -> new Moyennes.ValeurPonderee(regles.normaliser(BigDecimal.valueOf(n), new BigDecimal("20")), BigDecimal.valueOf(coef)))
                .toList();
        BigDecimal moyenne = Moyennes.moyennePonderee(valeurs, 2).orElseThrow();
        assertThat(moyenne).isBetween(BigDecimal.ZERO, regles.bareme().echelleMoyenne());
    }

    @Property
    void lesRangsCommencentA1EtNeDepassentPasLEffectif(@ForAll @Size(min = 1, max = 40) List<@IntRange(min = 0, max = 2000) Integer> centiemes) {
        List<BigDecimal> moyennes = centiemes.stream().map(c -> BigDecimal.valueOf(c, 2)).toList();
        List<Integer> rangs = Moyennes.rangs(moyennes);
        assertThat(rangs).contains(1);
        assertThat(rangs).allSatisfy(r -> assertThat(r).isBetween(1, moyennes.size()));
    }

    @Property
    void deuxMoyennesEgalesOntLeMemeRang(@ForAll @Size(min = 1, max = 30) List<@IntRange(min = 0, max = 20) Integer> notes,
                                         @ForAll @IntRange(min = 0, max = 20) int exAequo) {
        List<BigDecimal> moyennes = new java.util.ArrayList<>(notes.stream().map(BigDecimal::valueOf).toList());
        moyennes.add(BigDecimal.valueOf(exAequo));
        moyennes.add(new BigDecimal(exAequo + ".00"));
        List<Integer> rangs = Moyennes.rangs(moyennes);
        assertThat(rangs.get(rangs.size() - 1)).isEqualTo(rangs.get(rangs.size() - 2));
    }
}
