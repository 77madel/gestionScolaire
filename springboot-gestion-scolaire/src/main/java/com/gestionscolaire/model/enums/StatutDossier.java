package com.gestionscolaire.model.enums;

/** Statut du dossier d'inscription (Élève.statut_dossier / Inscription.statut). */
public enum StatutDossier {
    /** Dans la file « Inscriptions à valider ». */
    EN_ATTENTE("En attente"),
    /** Pièces manquantes : chez le secrétariat. */
    INCOMPLET("Incomplet"),
    /** Accepté pour une durée limitée, en attendant une pièce. */
    PROVISOIRE("Accueil provisoire"),
    /** Renvoyé au secrétariat avec un motif. */
    A_CORRIGER("À corriger"),
    VALIDE("Validé"),
    REJETE("Refusé"),
    /** Élève.statut_dossier seulement : parti dans un autre établissement. */
    TRANSFERE("Transféré"),
    /** Élève.statut_dossier seulement : a quitté l'école. */
    ABANDON("Abandon");

    private final String libelle;

    StatutDossier(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** L'élève suit les cours : appel, notes, frais et carte. */
    public boolean estAdmis() {
        return this == VALIDE || this == PROVISOIRE;
    }
}
