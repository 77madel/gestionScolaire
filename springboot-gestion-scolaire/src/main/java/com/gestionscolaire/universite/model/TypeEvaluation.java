package com.gestionscolaire.universite.model;

/** Type d'une épreuve : contrôle continu, examen, ou épreuve qui en remplace une autre. */
public enum TypeEvaluation {
    DEVOIR, INTERROGATION, TP, EXPOSE, PROJET, EXAMEN, REMPLACEMENT, RATTRAPAGE;

    public boolean isControleContinu() {
        return ordinal() < EXAMEN.ordinal();
    }

    /** Compte dans la moyenne de l'EC avec son propre poids. */
    public boolean isPonderee() {
        return isControleContinu() || this == EXAMEN;
    }

    /** 1 : contrôle continu et examen ; 2 : rattrapage. */
    public int session() {
        return this == RATTRAPAGE ? 2 : 1;
    }
}
