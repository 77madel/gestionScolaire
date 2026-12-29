package com.gestionscolaire.model.enums;

/** Réduction, ou prise en charge par un organisme (FRA-03). */
public enum TypeRemise {
    REMISE("Remise"),
    BOURSE("Bourse de l'école"),
    FRATRIE("Réduction de fratrie"),
    ETAT("Pris en charge par l'État"),
    ONG("Pris en charge par une ONG"),
    PARRAIN("Pris en charge par un parrain");

    private final String libelle;

    TypeRemise(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** La somme reste due à l'école, par l'organisme et non par la famille. */
    public boolean estPriseEnCharge() {
        return ordinal() >= ETAT.ordinal();
    }
}
