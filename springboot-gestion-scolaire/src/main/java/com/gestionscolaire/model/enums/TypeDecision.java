package com.gestionscolaire.model.enums;

/** Type de décision de fin d'année (Decision_Fin_Annee.type_decision). */
public enum TypeDecision {
    PASSAGE,
    REDOUBLEMENT,
    /** Autre série : décidé par le conseil, jamais proposé. */
    REORIENTATION,
    /** Jamais proposée : décidée par la direction après avoir entendu la famille. */
    EXCLUSION,
    SORTIE
}
