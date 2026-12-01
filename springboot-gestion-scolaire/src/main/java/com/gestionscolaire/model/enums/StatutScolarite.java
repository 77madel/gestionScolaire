package com.gestionscolaire.model.enums;

/** Statut de scolarité de l'élève (Élève.statut_scolarite). */
public enum StatutScolarite {
    ACTIF,
    /** En attente de la décision du conseil de classe (passage/redoublement/sortie). */
    EN_ATTENTE_DECISION,
    /**
     * Décision de passage/redoublement validée par l'administration, mais réinscription
     * (classe de la nouvelle année) pas encore validée - cf. règle "pas de passage effectif
     * sans validation explicite de la réinscription".
     */
    EN_ATTENTE_PASSAGE,
    REDOUBLANT,
    SORTI
}
