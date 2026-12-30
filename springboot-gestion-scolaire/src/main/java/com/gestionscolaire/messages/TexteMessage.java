package com.gestionscolaire.messages;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.enums.TypeMessageFamille;

import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/** Remplit les mots entre accolades d'un modèle. */
final class TexteMessage {

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");
    private static final String PHRASES = "(?<=[.!?])\\s+";

    private TexteMessage() {
    }

    /** Une phrase dont une valeur manque est retirée : mieux vaut un message plus court qu'un trou. */
    static String remplir(String modele, Map<String, String> valeurs) {
        List<String> completes = Arrays.stream(modele.split(PHRASES)).filter(p -> variables(p).stream().allMatch(v -> connue(valeurs, v))).toList();
        return VARIABLE.matcher(String.join(" ", completes)).replaceAll(m -> Matcher.quoteReplacement(valeurs.get(m.group(1)).trim()));
    }

    static boolean complet(String modele, Map<String, String> valeurs) {
        return variables(modele).stream().allMatch(v -> connue(valeurs, v));
    }

    /** Dans l'ordre où elles apparaissent : WhatsApp les compte ainsi. */
    static List<String> variables(String modele) {
        return VARIABLE.matcher(modele).results().map(m -> m.group(1)).distinct().toList();
    }

    private static boolean connue(Map<String, String> valeurs, String variable) {
        String valeur = valeurs.get(variable);
        return valeur != null && !valeur.isBlank();
    }

    /** Texte à faire accepter par Meta : {{1}} est le nom de l'école ; un modèle ne peut ni commencer ni finir par une valeur. */
    static String pourMeta(String modele) {
        List<String> noms = variables(modele);
        String texte = "Message de {{1}} : " + VARIABLE.matcher(modele).replaceAll(m -> "{{" + (noms.indexOf(m.group(1)) + 2) + "}}");
        return texte.matches("(?s).*}}\\s*[.!?]?") ? texte + (texte.endsWith("}}") ? "." : "") + " Merci." : texte;
    }

    static void verifier(TypeMessageFamille type, String modele) {
        List<String> inconnues = variables(modele).stream().filter(v -> !type.getVariables().contains(v)).toList();
        if (!inconnues.isEmpty()) {
            throw new RegleGestionException("Mot inconnu dans ce message : {" + inconnues.get(0) + "}. " + (type.getVariables().isEmpty() ? "Ce message n'a pas de mot à remplacer."
                    : "Vous pouvez utiliser " + type.getVariables().stream().map(v -> "{" + v + "}").collect(Collectors.joining(", ")) + "."));
        }
        if (VARIABLE.matcher(modele).replaceAll("").matches(".*[{}].*")) {
            throw new RegleGestionException("Une accolade est seule dans ce message : écrivez par exemple {" + (type.getVariables().isEmpty() ? "mot" : type.getVariables().get(0)) + "}.");
        }
    }
}
