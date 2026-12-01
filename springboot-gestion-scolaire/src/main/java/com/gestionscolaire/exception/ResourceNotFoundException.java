package com.gestionscolaire.exception;

import java.util.UUID;

/**
 * Levée lorsqu'une entité demandée n'existe pas en base (id inconnu).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String entite, UUID id) {
        super(entite + " introuvable avec l'id " + id);
    }

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
