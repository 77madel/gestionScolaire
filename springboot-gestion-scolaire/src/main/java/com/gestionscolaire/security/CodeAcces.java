package com.gestionscolaire.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/** Code de 60 bits tiré au hasard, trop long pour être deviné, qui ouvre un dossier sans compte. Seule son empreinte est gardée. */
public final class CodeAcces {

    /** Sans I, O, 0 ni 1, que l'on confond en recopiant. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LONGUEUR_CODE = 12;
    private static final SecureRandom HASARD = new SecureRandom();

    private CodeAcces() {
    }

    public static String tirerCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LONGUEUR_CODE; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(HASARD.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    public static String empreinte(String code) {
        String saisi = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(saisi.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** empreinte : null si aucun code n'a encore été remis. */
    public static boolean correspond(String code, String empreinte) {
        return empreinte != null && MessageDigest.isEqual(empreinte.getBytes(StandardCharsets.US_ASCII),
                empreinte(code).getBytes(StandardCharsets.US_ASCII));
    }
}
