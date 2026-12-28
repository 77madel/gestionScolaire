package com.gestionscolaire.universite.model;

/** Donnée du dossier dont chaque changement est conservé. */
public enum ChampIdentite {
    NOM(true),
    PRENOM(true),
    DATE_NAISSANCE(true),
    LIEU_NAISSANCE(true),
    SEXE(true),
    NATIONALITE(false),
    ADRESSE(false),
    TELEPHONE(false),
    EMAIL(false);

    private final boolean prouve;

    ChampIdentite(boolean prouve) {
        this.prouve = prouve;
    }

    /** Vrai si l'université peut demander une pièce pour le changer. */
    public boolean prouve() {
        return prouve;
    }
}
