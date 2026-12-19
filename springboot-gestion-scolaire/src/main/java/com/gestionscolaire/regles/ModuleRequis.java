package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Module;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Déclare le module dont dépend une route d'API (sur la méthode ou sur tout le contrôleur).
 * Si le profil de l'établissement de la requête n'active pas ce module, la route répond 404 :
 * on ne révèle pas l'existence d'une fonction qui n'existe pas pour cet établissement.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ModuleRequis {
    Module value();
}
