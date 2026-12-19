package com.gestionscolaire.regles;

import java.math.BigDecimal;

/**
 * Barème d'un cycle : note maximale autorisée pour une évaluation (une évaluation peut être
 * notée sur moins, ex. un devoir sur 10 en lycée) et échelle sur laquelle les moyennes sont
 * exprimées. Valeurs par défaut, à valider avec les textes officiels (cf. plan, étape 4).
 */
public record Bareme(BigDecimal noteMax, BigDecimal echelleMoyenne) {

    public static final Bareme SUR_10 = new Bareme(new BigDecimal("10"), new BigDecimal("10"));
    public static final Bareme SUR_20 = new Bareme(new BigDecimal("20"), new BigDecimal("20"));

    public boolean accepte(BigDecimal note) {
        return note != null && note.signum() >= 0 && note.compareTo(noteMax) <= 0;
    }
}
