package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;

/** Tentative de modifier une note transmise ou verrouillée : refusée, mais sa trace est gardée (SR-09). */
class NotesVerrouilleesException extends RegleGestionException {

    NotesVerrouilleesException(String message) {
        super(message);
    }
}
