package com.gestionscolaire.regles;

/** Modèle de carte d'identité scolaire selon le cycle. */
public enum ModeleCarte {
    SCOLAIRE_FONDAMENTAL("ÉLÈVE"),
    LYCEEN("LYCÉEN"),
    ETUDIANT("ÉTUDIANT");

    private final String qualite;

    ModeleCarte(String qualite) {
        this.qualite = qualite;
    }

    /** Qualité imprimée sous le nom du porteur (« LYCÉEN — 10e A »). */
    public String qualite() {
        return qualite;
    }

    /** Une université parle d'année académique. */
    public String libelleAnnee() {
        return this == ETUDIANT ? "Année académique" : "Année scolaire";
    }
}
