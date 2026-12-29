package com.gestionscolaire.model.enums;

/** Type de document justificatif rattaché à une inscription. */
public enum TypePieceJustificative {
    EXTRAIT_NAISSANCE("extrait de naissance ou jugement supplétif"),
    /** Tient lieu d'extrait de naissance. */
    JUGEMENT_SUPPLETIF("jugement supplétif"),
    BULLETIN_ANTERIEUR("bulletins de l'année précédente"),
    CERTIFICAT_SCOLARITE("certificat de scolarité"),
    CERTIFICAT_TRANSFERT("certificat de transfert"),
    ATTESTATION_DEF("attestation du DEF"),
    AUTRE("autre document");

    private final String libelle;

    TypePieceJustificative(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
