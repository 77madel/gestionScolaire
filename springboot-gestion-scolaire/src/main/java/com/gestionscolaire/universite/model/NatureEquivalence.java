package com.gestionscolaire.universite.model;

/** D'où vient la reconnaissance d'une UE. */
public enum NatureEquivalence {
    /** Études faites dans un autre établissement ou une autre formation. */
    EQUIVALENCE,
    /** UE acquise ici devant un jury, qu'un redoublant ne repasse pas (RG-EVA-05). */
    JURY
}
