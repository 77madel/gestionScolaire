package com.gestionscolaire.universite.model;

/** Motif d'une sortie. */
public enum MotifDepart {
    /** Seulement si le diplôme est au registre, qui seul le prouve (PR-10). */
    DIPLOME(false),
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
