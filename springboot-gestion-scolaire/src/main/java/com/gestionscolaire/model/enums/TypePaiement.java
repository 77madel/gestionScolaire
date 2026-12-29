package com.gestionscolaire.model.enums;

/** Frais d'une école (FRA-01). */
public enum TypePaiement {
    FRAIS_INSCRIPTION("Frais d'inscription"),
    TRANCHE_SCOLARITE("Scolarité"),
    TENUE("Tenue"),
    EXAMEN("Frais d'examen"),
    COTISATION_APE("Cotisation APE"),
    AUTRE("Autres frais");

    private final String libelle;

    TypePaiement(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
