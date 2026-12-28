package com.gestionscolaire.exception;

import com.gestionscolaire.model.enums.ExamenNational;

/** Décision de fin d'année d'une classe d'examen demandée avant la saisie du résultat (DEF, BAC). */
public class ResultatExamenManquantException extends RegleGestionException {

    public ResultatExamenManquantException(ExamenNational examen, String matricule) {
        super("Le résultat au " + examen.libelle() + " de l'élève " + matricule
                + " n'est pas saisi : aucune décision de passage ne peut être prise sans lui.");
    }
}
