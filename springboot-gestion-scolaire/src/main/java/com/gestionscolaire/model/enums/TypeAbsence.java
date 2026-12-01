package com.gestionscolaire.model.enums;

/**
 * Type de ligne de la table Absence. ABSENCE/RETARD concernent un élève ;
 * ABSENCE_ENSEIGNANT/REMPLACEMENT/DEPLACEMENT concernent une modification ponctuelle
 * de l'emploi du temps - cf. EDT-06.
 */
public enum TypeAbsence {
    ABSENCE,
    RETARD,
    ABSENCE_ENSEIGNANT,
    REMPLACEMENT,
    DEPLACEMENT
}
