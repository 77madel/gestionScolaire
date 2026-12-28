package com.gestionscolaire.universite.model;

/** État d'une demande d'étudiant (EF-REC-04). */
public enum StatutDemande {
    RECUE,
    EN_COURS,
    ACCEPTEE,
    REFUSEE,
    RETIREE;

    public boolean estOuverte() {
        return this == RECUE || this == EN_COURS;
    }
}
