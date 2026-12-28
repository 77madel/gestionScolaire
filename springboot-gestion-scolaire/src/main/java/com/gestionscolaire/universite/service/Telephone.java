package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;

import java.util.regex.Pattern;

/** Numéros maliens à huit chiffres, avec un indicatif international possible (PR-06). */
final class Telephone {

    private static final Pattern MALIEN = Pattern.compile("(\\+223)?\\d{8}");
    private static final Pattern ETRANGER = Pattern.compile("\\+(?!223)[1-9]\\d{7,14}");

    private Telephone() {
    }

    /** Une passerelle SMS veut l'indicatif du pays. */
    static String international(String numero) {
        String compact = numero.replaceAll("[\\s.\\-()]", "").replaceFirst("^00", "+");
        return compact.matches("\\d{8}") ? "+223" + compact : compact;
    }

    /** Numéro sans espaces ni ponctuation, « 00 » remplacé par « + » et indicatif du Mali retiré ; null si vide. */
    static String normaliser(String saisi) {
        if (saisi == null || saisi.isBlank()) {
            return null;
        }
        String numero = saisi.replaceAll("[\\s.\\-()]", "").replaceFirst("^00", "+");
        if (MALIEN.matcher(numero).matches()) {
            return numero.substring(numero.length() - 8);
        }
        if (ETRANGER.matcher(numero).matches()) {
            return numero;
        }
        throw new RegleGestionException("Le numéro « " + saisi.trim()
                + " » n'est pas valide : huit chiffres, ou l'indicatif du pays précédé de +.");
    }
}
