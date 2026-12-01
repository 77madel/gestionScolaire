package com.gestionscolaire.exception;

/**
 * Levée lorsqu'une opération viole une règle de gestion du cahier des charges
 * (ex. conflit d'emploi du temps, double inscription, effectif dépassé...).
 */
public class RegleGestionException extends RuntimeException {

    public RegleGestionException(String message) {
        super(message);
    }
}
