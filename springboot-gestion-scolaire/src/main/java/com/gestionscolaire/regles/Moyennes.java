package com.gestionscolaire.regles;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Calculs communs à tous les cycles : moyenne pondérée et rang. Arrondi unique : au plus proche
 * (HALF_UP), au nombre de décimales demandé.
 */
public final class Moyennes {

    private Moyennes() {
    }

    public record ValeurPonderee(BigDecimal valeur, BigDecimal coefficient) {
    }

    /** Moyenne pondérée par les coefficients ; vide s'il n'y a aucune note ou si les coefficients sont nuls. */
    public static Optional<BigDecimal> moyennePonderee(Collection<ValeurPonderee> valeurs, int decimales) {
        BigDecimal somme = BigDecimal.ZERO;
        BigDecimal coefficients = BigDecimal.ZERO;
        for (ValeurPonderee v : valeurs) {
            somme = somme.add(v.valeur().multiply(v.coefficient()));
            coefficients = coefficients.add(v.coefficient());
        }
        if (coefficients.signum() == 0) {
            return Optional.empty();
        }
        return Optional.of(somme.divide(coefficients, decimales, RoundingMode.HALF_UP));
    }

    /** Décimales gardées par une moyenne de matière ; elle s'affiche avec deux. */
    public static final int DECIMALES_MATIERE = 6;

    public static BigDecimal affichee(BigDecimal moyenne) {
        return moyenne == null ? null : moyenne.setScale(2, RoundingMode.HALF_UP);
    }

    /** Moyenne d'une matière. Tant qu'il n'existe qu'une des deux parties, elle compte seule, quel que soit son poids. */
    public static Optional<BigDecimal> deMatiere(Collection<ValeurPonderee> notesDeClasse, Collection<ValeurPonderee> compositions,
                                                 ReglesCycle.Poids poids) {
        return Optional.ofNullable(parties(notesDeClasse, compositions, poids).moyenne());
    }

    /** Note de classe, composition et moyenne d'une matière ; null pour ce qui n'est pas noté. */
    public record Parties(BigDecimal classe, BigDecimal composition, BigDecimal moyenne) {
    }

    public static Parties parties(Collection<ValeurPonderee> notesDeClasse, Collection<ValeurPonderee> compositions, ReglesCycle.Poids poids) {
        BigDecimal classe = moyennePonderee(notesDeClasse, DECIMALES_MATIERE).orElse(null);
        BigDecimal composition = moyennePonderee(compositions, DECIMALES_MATIERE).orElse(null);
        if (classe == null || composition == null) {
            return new Parties(classe, composition, classe == null ? composition : classe);
        }
        return new Parties(classe, composition, moyennePonderee(List.of(new ValeurPonderee(classe, poids.classe()), new ValeurPonderee(composition, poids.composition())), DECIMALES_MATIERE).orElse(null));
    }

    /** Rang d'une moyenne parmi celles de la classe : 1 + nombre de moyennes strictement supérieures. */
    public static int rangDe(BigDecimal moyenne, Collection<BigDecimal> moyennesDeLaClasse) {
        int rang = 1;
        for (BigDecimal autre : moyennesDeLaClasse) {
            if (autre.compareTo(moyenne) > 0) {
                rang++;
            }
        }
        return rang;
    }

    /** Rangs avec ex æquo, dans l'ordre des moyennes données : 15, 12, 12, 9 -> 1, 2, 2, 4. */
    public static List<Integer> rangs(List<BigDecimal> moyennes) {
        List<Integer> rangs = new ArrayList<>(moyennes.size());
        for (BigDecimal moyenne : moyennes) {
            rangs.add(rangDe(moyenne, moyennes));
        }
        return rangs;
    }
}
