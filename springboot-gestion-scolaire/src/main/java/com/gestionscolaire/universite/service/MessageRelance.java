package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remplace les mots entre accolades d'un modèle de relance (EF-FIN-11). */
final class MessageRelance {

    private static final List<String> MOTS = List.of("prenom", "nom", "matricule", "formation", "annee", "retard", "reste", "echeance", "universite");
    private static final Pattern MOT = Pattern.compile("\\{([^{}]*)}");

    private MessageRelance() {
    }

    static void verifier(String modele) {
        Matcher m = MOT.matcher(modele);
        while (m.find()) {
            if (!MOTS.contains(m.group(1))) {
                throw new RegleGestionException("« {" + m.group(1) + "} » est inconnu. Mots possibles : {" + String.join("}, {", MOTS) + "}.");
            }
        }
    }

    static String remplir(String modele, Map<String, String> valeurs) {
        return MOT.matcher(modele).replaceAll(m -> Matcher.quoteReplacement(valeurs.getOrDefault(m.group(1), "")));
    }
}
