package com.gestionscolaire.universite.service;

import java.text.Normalizer;

/** Un caractère hors de l'alphabet GSM fait passer un SMS de 160 à 70 caractères : on remplace ceux qui ont un équivalent. */
final class TexteSms {

    /** Quatre SMS. */
    static final int MAX = 612;
    private static final String GSM = "@£$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà";
    /** Comptés double par l'opérateur. */
    private static final String DOUBLES = "^{}\\[~]|€";

    private TexteSms() {
    }

    static String adapter(String texte) {
        String simple = texte.replace('’', '\'').replaceAll("«[\\s\\u00A0\\u202F]*|[\\s\\u00A0\\u202F]*»|[“”]", "\"").replace("…", "...").replaceAll("[–—]", "-").replaceAll("[\\u00A0\\u202F]", " ")
                .replace("œ", "oe").replace("Œ", "OE");
        StringBuilder sms = new StringBuilder();
        simple.codePoints().mapToObj(Character::toString).forEach(c -> {
            String nu = Normalizer.normalize(c, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            sms.append(connu(c) || !connu(nu) ? c : nu);
        });
        return sms.toString().replaceAll("\\s*\\n\\s*", "\n").trim();
    }

    static String couper(String sms) {
        return sms.length() <= MAX ? sms : sms.substring(0, MAX - 3) + "...";
    }

    /** SMS que l'opérateur compte pour ce texte. */
    static int segments(String sms) {
        boolean gsm = sms.codePoints().mapToObj(Character::toString).allMatch(TexteSms::connu);
        int longueur = gsm ? sms.length() + (int) sms.chars().filter(c -> DOUBLES.indexOf(c) >= 0).count() : sms.length();
        int seul = gsm ? 160 : 70;
        int partie = gsm ? 153 : 67;
        return longueur <= seul ? 1 : (longueur + partie - 1) / partie;
    }

    private static boolean connu(String caractere) {
        return !caractere.isEmpty() && (GSM.contains(caractere) || DOUBLES.contains(caractere));
    }
}
