package com.gestionscolaire.classes;

import com.gestionscolaire.classes.Repartiteur.Candidat;
import com.gestionscolaire.dto.ClassesDtos.Etendue;
import com.gestionscolaire.dto.ClassesDtos.Fratries;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class RepartiteurTest {

    private static final int[] TROIS = {50, 50, 50};

    /** 120 élèves inscrits dans l'ordre d'arrivée : la première classe est pleine, la dernière presque vide. */
    private static List<Candidat> eleves() {
        Random hasard = new Random(7);
        List<Candidat> eleves = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            eleves.add(new Candidat(i < 54, i % 10 == 0, i % 7 == 0 ? null : 6 + hasard.nextDouble() * 10, i < 6 ? i / 2 + 1 : 0, Math.min(i / 50, 2)));
        }
        return eleves;
    }

    @Test
    void uneRepartitionCompleteEquilibreTout() {
        List<Candidat> eleves = eleves();
        int[] choix = new Repartiteur(eleves, TROIS, Etendue.COMPLETE, Fratries.INDIFFERENT).repartir();
        for (int c = 0; c < 3; c++) {
            assertThat(compter(choix, c, i -> true)).isEqualTo(40);
            assertThat(compter(choix, c, i -> eleves.get(i).fille())).isEqualTo(18);
            assertThat(compter(choix, c, i -> eleves.get(i).redoublant())).isEqualTo(4);
            int classe = c;
            double moyenne = IntStream.range(0, 120).filter(i -> choix[i] == classe && eleves.get(i).moyenne() != null).mapToDouble(i -> eleves.get(i).moyenne()).average().orElseThrow();
            assertThat(moyenne).isBetween(10.4, 11.6);
        }
    }

    @Test
    void leMinimumDeChangementsNeRemuePasToutLeMonde() {
        List<Candidat> eleves = eleves();
        int[] choix = new Repartiteur(eleves, TROIS, Etendue.MINIMUM, Fratries.INDIFFERENT).repartir();
        for (int c = 0; c < 3; c++) {
            assertThat(compter(choix, c, i -> true)).isBetween(39L, 41L);
            assertThat(compter(choix, c, i -> eleves.get(i).fille())).isBetween(16L, 20L);
        }
        assertThat(IntStream.range(0, 120).filter(i -> choix[i] != eleves.get(i).classe()).count()).isBetween(20L, 60L);
        // Une répartition déjà équilibrée ne bouge plus.
        List<Candidat> stables = IntStream.range(0, 120).mapToObj(i -> new Candidat(eleves.get(i).fille(), eleves.get(i).redoublant(), eleves.get(i).moyenne(), 0, choix[i])).toList();
        assertThat(new Repartiteur(stables, TROIS, Etendue.MINIMUM, Fratries.INDIFFERENT).repartir()).containsExactly(choix);
    }

    @Test
    void lesFratriesSeRetrouventOuSeSeparentSelonLeChoix() {
        List<Candidat> eleves = eleves();
        int[] ensemble = new Repartiteur(eleves, TROIS, Etendue.COMPLETE, Fratries.ENSEMBLE).repartir(), separees = new Repartiteur(eleves, TROIS, Etendue.COMPLETE, Fratries.SEPAREES).repartir();
        for (int f = 0; f < 6; f += 2) {
            assertThat(ensemble[f]).isEqualTo(ensemble[f + 1]);
            assertThat(separees[f]).isNotEqualTo(separees[f + 1]);
        }
    }

    @Test
    void uneClassePlusPetiteRecoitMoinsDElevesEtNeDepassePas() {
        int[] choix = new Repartiteur(eleves(), new int[]{60, 60, 30}, Etendue.COMPLETE, Fratries.INDIFFERENT).repartir();
        assertThat(compter(choix, 2, i -> true)).isBetween(23L, 25L);
    }

    private static long compter(int[] choix, int classe, IntPredicate critere) {
        return IntStream.range(0, choix.length).filter(i -> choix[i] == classe && critere.test(i)).count();
    }
}
