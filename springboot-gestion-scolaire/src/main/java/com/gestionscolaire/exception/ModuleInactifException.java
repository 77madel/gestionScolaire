package com.gestionscolaire.exception;

/** Route d'un module que le profil de l'établissement n'active pas : traitée comme une ressource inexistante (404). */
public class ModuleInactifException extends RuntimeException {

    public ModuleInactifException() {
        super("Ressource introuvable.");
    }
}
