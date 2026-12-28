package com.gestionscolaire.model.enums;

/** Examen national de fin de cycle (Mali) : DEF en fin de 9e année, baccalauréat en Terminale. */
public enum ExamenNational {
    DEF(Module.EXAMEN_DEF, "DEF"),
    BAC(Module.EXAMEN_BAC, "baccalauréat");

    private final Module module;
    private final String libelle;

    ExamenNational(Module module, String libelle) {
        this.module = module;
        this.libelle = libelle;
    }

    /** Module du profil qui doit être actif pour gérer cet examen. */
    public Module module() {
        return module;
    }

    public String libelle() {
        return libelle;
    }
}
