package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Sens d'une opération : son montant est toujours positif (RG-FIN-01). */
@Getter
@RequiredArgsConstructor
public enum TypeOperation {
    VERSEMENT(1),
    /** Écriture inverse d'un versement (RG-FIN-04). */
    ANNULATION(-1),
    /** Trop-perçu d'une inscription, reporté sur une autre du même étudiant. */
    AVANCE_UTILISEE(-1),
    AVANCE_RECUE(1);

    private final int signe;
}
