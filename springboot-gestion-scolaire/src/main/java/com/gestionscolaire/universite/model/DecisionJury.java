package com.gestionscolaire.universite.model;

public enum DecisionJury {
    VALIDE("Validé"),
    RATTRAPAGE("Rattrapage"),
    AJOURNE("Ajourné"),
    /** L'étudiant passe, mais devra rattraper les crédits qui manquent (RG-EVA-10). */
    DETTE("Passage avec dette"),
    EXCLUSION("Exclusion");

    private final String libelle;

    DecisionJury(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
