package com.gestionscolaire.universite.model;

/** Suivi d'une séance ; reportée ou annulée, elle n'occupe plus personne. */
public enum StatutSeance {
    PLANIFIEE, FAITE, REPORTEE, ANNULEE;

    public boolean occupe() {
        return this == PLANIFIEE || this == FAITE;
    }
}
