package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remplace les mots entre accolades d'un modèle de message (EF-POR-05). */
final class MotsMessage {

    private static final Pattern MOT = Pattern.compile("\\{([^{}]*)}");

    private MotsMessage() {
    }

    static void verifier(String modele, List<String> mots) {
        Matcher m = MOT.matcher(modele);
        while (m.find()) {
            if (!mots.contains(m.group(1))) {
                throw new RegleGestionException("« {" + m.group(1) + "} » est inconnu. Mots possibles : {" + String.join("}, {", mots) + "}.");
            }
        }
    }

    static String remplir(String modele, Map<String, String> valeurs) {
        return MOT.matcher(modele).replaceAll(m -> Matcher.quoteReplacement(valeurs.getOrDefault(m.group(1), "")));
    }
}
