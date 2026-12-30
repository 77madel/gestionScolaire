package com.gestionscolaire.model.enums;

/** Une case vide n'est jamais un zéro (NOT-11) : seul NOTE porte une valeur. */
public enum StatutNote {
    NOTE, ABSENT_JUSTIFIE, ABSENT_NON_JUSTIFIE, NON_NOTE
}
