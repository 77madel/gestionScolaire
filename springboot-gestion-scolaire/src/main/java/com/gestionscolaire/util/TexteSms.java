package com.gestionscolaire.util;

import java.text.Normalizer;

/** Un SMS sans accent tient en un seul message (annexe B). */
public final class TexteSms {

    private TexteSms() {
    }

    public static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('’', '\'').replace("«", "\"").replace("»", "\"").replace("°", "o").replace("œ", "oe");
    }

    /** Nombre de SMS comptés par l'opérateur pour ce texte. */
    public static int segments(String texte) {
        String envoye = sansAccent(texte);
        boolean simple = envoye.chars().allMatch(c -> c < 128);
        int seul = simple ? 160 : 70, coupe = simple ? 153 : 67;
        return envoye.length() <= seul ? 1 : (envoye.length() + coupe - 1) / coupe;
    }
}
