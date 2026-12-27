package com.gestionscolaire.universite.model;

/** Sanctions qu'une université prononce ; AUTRE se précise. */
public enum TypeSanction {
    AVERTISSEMENT,
    BLAME,
    ANNULATION_EPREUVE,
    INTERDICTION_EXAMEN,
    EXCLUSION_TEMPORAIRE,
    EXCLUSION_DEFINITIVE,
    AUTRE;

    /** Vrai si elle court sur une période. */
    public boolean aDesDates() {
        return this == INTERDICTION_EXAMEN || this == EXCLUSION_TEMPORAIRE;
    }
}
