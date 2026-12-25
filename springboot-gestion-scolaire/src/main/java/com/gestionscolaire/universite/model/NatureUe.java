package com.gestionscolaire.universite.model;

/** Nature d'une unité d'enseignement. */
public enum NatureUe {
    FONDAMENTALE,
    TRANSVERSALE,
    /** L'étudiant choisit une seule UE par groupe d'options. */
    OPTIONNELLE,
    LIBRE
}
