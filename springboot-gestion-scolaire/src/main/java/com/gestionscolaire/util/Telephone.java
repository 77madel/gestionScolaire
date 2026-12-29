package com.gestionscolaire.util;

import com.gestionscolaire.exception.RegleGestionException;

import java.util.regex.Pattern;

/** Numéros maliens à huit chiffres, avec un indicatif international possible (PR-06). */
public final class Telephone {

    /** Deux numéros sont les mêmes quand leurs huit derniers chiffres le sont : l'indicatif et les espaces ne comptent pas. */
    public static final int CHIFFRES = 8;
    private static final Pattern MALIEN = Pattern.compile("(\\+223)?\\d{8}");
    private static final Pattern ETRANGER = Pattern.compile("\\+(?!223)[1-9]\\d{7,14}");

    private Telephone() {
    }

    /** null si le numéro est trop court pour être comparé. */
    public static String fin(String numero) {
        String chiffres = numero == null ? "" : numero.replaceAll("\\D", "");
        return chiffres.length() < CHIFFRES ? null : chiffres.substring(chiffres.length() - CHIFFRES);
    }

    /** Une passerelle SMS veut l'indicatif du pays. */
    public static String international(String numero) {
        String compact = numero.replaceAll("[\\s.\\-()]", "").replaceFirst("^00", "+");
        return compact.matches("\\d{8}") ? "+223" + compact : compact;
    }

    /** Numéro sans espaces ni ponctuation, « 00 » remplacé par « + » et indicatif du Mali retiré ; null si vide. */
    public static String normaliser(String saisi) {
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
