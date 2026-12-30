package com.gestionscolaire.model.enums;

/** Administration qui demande un état statistique : centre d'animation pédagogique, académie d'enseignement. */
public enum DestinataireEtat {
    CAP("le CAP"), AE("l'académie"), AUTRE("l'administration");

    private final String libelle;

    DestinataireEtat(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
