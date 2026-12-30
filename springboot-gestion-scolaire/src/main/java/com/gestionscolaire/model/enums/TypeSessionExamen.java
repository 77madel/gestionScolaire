package com.gestionscolaire.model.enums;

/** Examen national, examen blanc ou compositions de l'école. */
public enum TypeSessionExamen {
    DEF(ExamenNational.DEF, "DEF"),
    BAC(ExamenNational.BAC, "Baccalauréat"),
    CAP(ExamenNational.CAP, "CAP"),
    BT(ExamenNational.BT, "BT"),
    BLANC(null, "Examen blanc"),
    COMPOSITION(null, "Compositions");

    private final ExamenNational examen;
    private final String libelle;

    TypeSessionExamen(ExamenNational examen, String libelle) {
        this.examen = examen;
        this.libelle = libelle;
    }

    /** Null si l'examen n'est pas national. */
    public ExamenNational examen() {
        return examen;
    }

    public String libelle() {
        return libelle;
    }
}
