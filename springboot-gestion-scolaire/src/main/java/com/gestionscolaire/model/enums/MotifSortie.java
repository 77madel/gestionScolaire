package com.gestionscolaire.model.enums;

/** Motif de sortie d'un élève (Sortie_Eleve.motif). */
public enum MotifSortie {
    DIPLOME,
    DEMISSION,
    TRANSFERT,
    EXCLUSION,
    /** Admis au DEF dans un établissement sans lycée : l'élève poursuit dans un lycée (étape 5). */
    ORIENTE_LYCEE,
    /** Non admis à l'examen, et ne redouble pas. */
    NON_ADMIS
}
