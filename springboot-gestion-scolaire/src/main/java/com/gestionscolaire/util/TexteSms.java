package com.gestionscolaire.util;

import java.text.Normalizer;

/** Un SMS sans accent tient en un seul message (annexe B). */
public final class TexteSms {

    private TexteSms() {
    }

    public static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('’', '\'').replace("«", "\"").replace("»", "\"");
    }
}
