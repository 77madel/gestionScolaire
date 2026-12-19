package com.gestionscolaire.exception;

/**
 * Lien envoyé par e-mail (activation de compte ou réinitialisation de mot de passe) déjà utilisé
 * ou expiré : renvoyé en 410 Gone, cf. GlobalExceptionHandler (étape 7).
 */
public class LienExpireException extends RegleGestionException {
    public LienExpireException(String message) {
        super(message);
    }
}
