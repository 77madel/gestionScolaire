package com.gestionscolaire.universite.model;

/** Document du dossier d'un enseignant. */
public enum TypePieceEnseignant {
    IDENTITE, DIPLOME, CV,
    /** Accord de l'employeur principal. */
    AUTORISATION,
    BANQUE, AUTRE
}
