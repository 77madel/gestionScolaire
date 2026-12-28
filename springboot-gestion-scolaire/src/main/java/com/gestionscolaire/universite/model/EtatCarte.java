package com.gestionscolaire.universite.model;

public enum EtatCarte {
    ACTIVE,
    PERDUE,
    /** Une carte plus récente a été éditée après un changement dans le dossier. */
    REMPLACEE,
    /** L'étudiant est sorti ; s'il revient, il lui faut une nouvelle carte. */
    ANNULEE
}
