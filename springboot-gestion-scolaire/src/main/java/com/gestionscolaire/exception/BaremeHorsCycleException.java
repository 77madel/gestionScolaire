package com.gestionscolaire.exception;

import java.math.BigDecimal;

/** Barème d'évaluation supérieur à la note maximale du cycle de la classe (ex. sur 20 en 3e année). */
public class BaremeHorsCycleException extends RegleGestionException {

    public BaremeHorsCycleException(BigDecimal noteMax) {
        super("Dans ce cycle, une évaluation est notée sur " + noteMax.stripTrailingZeros().toPlainString() + " au plus.");
    }
}
