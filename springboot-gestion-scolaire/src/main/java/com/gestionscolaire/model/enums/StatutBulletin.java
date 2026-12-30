package com.gestionscolaire.model.enums;

/** Un bulletin publié ne change plus : une correction en publie un autre, qui le remplace (règle 13). */
public enum StatutBulletin {
    BROUILLON, CONTROLE, PUBLIE, REMPLACE
}
