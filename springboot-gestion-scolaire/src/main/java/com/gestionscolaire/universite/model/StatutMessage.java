package com.gestionscolaire.universite.model;

public enum StatutMessage {
    EN_ATTENTE,
    /** Accepté par le serveur de courriel ou la passerelle SMS. */
    ENVOYE,
    ECHEC,
    /** Le nombre de SMS du mois est atteint. */
    PLAFOND,
    /** Ni courriel ou ni téléphone connu, selon le canal. */
    SANS_ADRESSE,
    /** L'annonce a été retirée avant l'envoi. */
    ANNULE
}
