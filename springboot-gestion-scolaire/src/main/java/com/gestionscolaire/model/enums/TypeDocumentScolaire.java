package com.gestionscolaire.model.enums;

import lombok.Getter;

/** Documents administratifs numérotés, vérifiables par QR code (DOC-01, DOC-02). */
@Getter
public enum TypeDocumentScolaire {
    CERTIFICAT_SCOLARITE("CS", "Certificat de scolarité"),
    CERTIFICAT_TRANSFERT("CT", "Certificat de transfert"),
    ATTESTATION_FREQUENTATION("AF", "Attestation de fréquentation"),
    RELEVE_NOTES("RN", "Relevé de notes"),
    LISTE_CLASSE("LC", "Liste de classe");

    private final String prefixe;
    private final String libelle;

    TypeDocumentScolaire(String prefixe, String libelle) {
        this.prefixe = prefixe;
        this.libelle = libelle;
    }
}
