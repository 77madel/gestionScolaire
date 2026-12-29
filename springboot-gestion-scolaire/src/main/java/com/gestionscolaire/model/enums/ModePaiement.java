package com.gestionscolaire.model.enums;

/** Moyen de paiement (FRA-04). */
public enum ModePaiement {
    ESPECES("Espèces"),
    CHEQUE("Chèque"),
    VIREMENT("Virement"),
    ORANGE_MONEY("Orange Money"),
    MOOV_MONEY("Moov Money"),
    WAVE("Wave"),
    AUTRE_MOBILE("Autre paiement mobile");

    private final String libelle;

    ModePaiement(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** La référence d'un opérateur est unique : elle évite d'enregistrer deux fois le même envoi. */
    public boolean estMobile() {
        return ordinal() >= ORANGE_MONEY.ordinal();
    }
}
