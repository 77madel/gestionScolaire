package com.gestionscolaire.universite.model;

/** Motif d'une sortie. Le diplôme s'y ajoutera avec le registre des diplômes, qui seul le prouve (PR-10). */
public enum MotifDepart {
    ABANDON(true),
    /** Son compte reste ouvert : il a encore ses documents à demander. */
    TRANSFERT(false),
    EXCLUSION(true),
    DECES(true);

    private final boolean fermeLeCompte;

    MotifDepart(boolean fermeLeCompte) {
        this.fermeLeCompte = fermeLeCompte;
    }

    public boolean fermeLeCompte() {
        return fermeLeCompte;
    }
}
