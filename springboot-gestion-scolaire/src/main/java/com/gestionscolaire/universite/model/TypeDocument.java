package com.gestionscolaire.universite.model;

/** Documents officiels de fin de formation ; le préfixe commence leur numéro. */
public enum TypeDocument {
    ATTESTATION("AR", "attestation de réussite"),
    DIPLOME("DI", "diplôme"),
    SUPPLEMENT("SD", "supplément au diplôme");

    private final String prefixe;
    private final String libelle;

    TypeDocument(String prefixe, String libelle) {
        this.prefixe = prefixe;
        this.libelle = libelle;
    }

    public String getPrefixe() {
        return prefixe;
    }

    public String getLibelle() {
        return libelle;
    }
}
