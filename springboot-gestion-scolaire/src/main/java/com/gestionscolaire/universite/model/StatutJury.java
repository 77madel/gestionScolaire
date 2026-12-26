package com.gestionscolaire.universite.model;

public enum StatutJury {
    /** Constitué, ou suspendu pour corriger une note. */
    PREPARE,
    /** Le jury délibère : les notes et les règles ne bougent plus. */
    OUVERT,
    SIGNE
}
