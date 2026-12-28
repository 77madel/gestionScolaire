package com.gestionscolaire.model.enums;

/**
 * Cycle d'enseignement d'un niveau (Niveau.cycle). Les règles de notation, d'organisation de
 * l'année et de décision de fin d'année se déduisent de classe -> niveau -> cycle : un groupe
 * scolaire (fondamental + lycée) applique ainsi les bonnes règles à chacune de ses classes.
 */
public enum Cycle {
    /** Fondamental, premier cycle : 1re à 6e année. */
    FONDAMENTAL_1,
    /** Fondamental, second cycle : 7e à 9e année (examen du DEF). */
    FONDAMENTAL_2,
    /** Secondaire : 10e, 11e, Terminale (baccalauréat). */
    SECONDAIRE,
    /** Enseignement supérieur, système LMD. */
    UNIVERSITE
}
