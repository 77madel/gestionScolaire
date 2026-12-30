package com.gestionscolaire.exception;

/** La photo ne convient pas à une carte. Une personne qui la voit peut la garder quand même. */
public class PhotoRefuseeException extends RuntimeException {

    public PhotoRefuseeException(String message) {
        super(message);
    }
}
