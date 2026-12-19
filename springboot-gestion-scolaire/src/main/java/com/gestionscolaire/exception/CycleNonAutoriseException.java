package com.gestionscolaire.exception;

/** Un niveau dont le cycle n'appartient pas au profil de l'établissement (409, comme toute règle de gestion). */
public class CycleNonAutoriseException extends RegleGestionException {

    public static final String MESSAGE = "Ce niveau n'appartient pas au profil de l'établissement";

    public CycleNonAutoriseException() {
        super(MESSAGE);
    }

    public CycleNonAutoriseException(String message) {
        super(message);
    }
}
