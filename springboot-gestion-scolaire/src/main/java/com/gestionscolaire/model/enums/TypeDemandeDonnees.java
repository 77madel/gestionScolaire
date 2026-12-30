package com.gestionscolaire.model.enums;

/** Ce qu'une famille peut demander pour les données de son enfant (DCP-04). */
public enum TypeDemandeDonnees {
    ACCES, CORRECTION, OPPOSITION, EFFACEMENT;

    public String libelle() {
        return switch (this) {
            case ACCES -> "voir les données";
            case CORRECTION -> "corriger une donnée";
            case OPPOSITION -> "refuser une utilisation";
            case EFFACEMENT -> "effacer des données";
        };
    }
}
