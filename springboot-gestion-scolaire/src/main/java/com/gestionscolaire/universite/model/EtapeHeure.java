package com.gestionscolaire.universite.model;

/** Où en est une séance terminée, du cours donné au paiement (EF-ENS-05, 06). */
public enum EtapeHeure {
    NON_DECLAREE, A_VALIDER, A_APPROUVER, APPROUVEE,
    /** Dans un état de vacation pas encore payé. */
    EN_PAIEMENT,
    PAYEE
}
