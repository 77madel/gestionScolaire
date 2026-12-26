package com.gestionscolaire.universite.model;

/** Ce qu'une demande concerne : cela fixe ce que l'étudiant doit préciser. */
public enum NatureDemande {
    /** Attestation, relevé, duplicata ou autre : un message suffit. */
    SIMPLE,
    CONTESTATION,
    CHANGEMENT_FILIERE,
    TRANSFERT
}
