package com.gestionscolaire.universite.model;

/** Une réservation est prête quand un exemplaire est mis de côté. */
public enum StatutReservation {
    EN_ATTENTE,
    PRETE,
    SERVIE,
    ANNULEE,
    EXPIREE
}
