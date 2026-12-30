package com.gestionscolaire.model.enums;

/** Examen national (Mali) : DEF en fin de 9e année, baccalauréat en Terminale, CAP et BT dans les classes techniques. */
public enum ExamenNational {
    DEF(Module.EXAMEN_DEF, "DEF"),
    BAC(Module.EXAMEN_BAC, "baccalauréat"),
    CAP(Module.EXAMEN_BAC, "CAP"),
    BT(Module.EXAMEN_BAC, "BT");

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
