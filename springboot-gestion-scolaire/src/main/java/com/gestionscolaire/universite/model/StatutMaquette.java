package com.gestionscolaire.universite.model;

/** Cycle de vie d'une maquette : seul un brouillon se modifie, une maquette validée est verrouillée. */
public enum StatutMaquette {
    BROUILLON, SOUMISE, VALIDEE, ARCHIVEE
}
