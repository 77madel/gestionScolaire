package com.gestionscolaire.exception;

/**
 * Le profil d'un établissement ne change plus dès qu'il a des inscriptions : les règles de calcul
 * déjà appliquées (notes, bulletins, décisions) en dépendent. Un changement passe alors par une
 * procédure d'administration avec migration des données.
 */
public class ProfilVerrouilleException extends RegleGestionException {

    public ProfilVerrouilleException() {
        super("Le profil de l'établissement ne peut plus être modifié : des élèves y sont déjà inscrits.");
    }
}
