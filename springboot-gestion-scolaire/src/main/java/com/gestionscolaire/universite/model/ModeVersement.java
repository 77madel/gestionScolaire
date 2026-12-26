package com.gestionscolaire.universite.model;

/** Moyen de paiement d'un versement. */
public enum ModeVersement {
    ESPECES, MOBILE_MONEY, VIREMENT, CHEQUE,
    /** Trop-perçu reporté d'une autre inscription : aucun argent n'est reçu. */
    AVANCE
}
