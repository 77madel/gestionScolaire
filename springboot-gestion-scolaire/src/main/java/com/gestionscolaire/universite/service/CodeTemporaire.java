package com.gestionscolaire.universite.service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.OptionalLong;

/** Codes à six chiffres des applications d'authentification (RFC 6238 : SHA-1, 30 secondes), et chiffrement de leur clé. */
final class CodeTemporaire {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int OCTETS_CLE = 20;
    private static final int PAS_SECONDES = 30;
    /** L'horloge du téléphone peut avoir un intervalle d'avance ou de retard. */
    private static final int TOLERANCE = 1;
    private static final int OCTETS_IV = 12;
    private static final int BITS_CONTROLE = 128;
    private static final SecureRandom HASARD = new SecureRandom();

    private CodeTemporaire() {
    }

    static byte[] tirerCle() {
        byte[] cle = new byte[OCTETS_CLE];
        HASARD.nextBytes(cle);
        return cle;
    }

    /** Écriture que l'on recopie dans l'application quand on ne peut pas lire le QR code. */
    static String base32(byte[] octets) {
        StringBuilder texte = new StringBuilder();
        int tampon = 0;
        int bits = 0;
        for (byte octet : octets) {
            tampon = tampon << 8 | octet & 0xff;
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                texte.append(BASE32.charAt(tampon >> bits & 31));
            }
        }
        if (bits > 0) {
            texte.append(BASE32.charAt(tampon << 5 - bits & 31));
        }
        return texte.toString();
    }

    static long pas(long secondes) {
        return secondes / PAS_SECONDES;
    }

    static String code(byte[] cle, long pas) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(cle, "HmacSHA1"));
            byte[] empreinte = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(pas).array());
            int debut = empreinte[empreinte.length - 1] & 0xf;
            int nombre = ByteBuffer.wrap(empreinte, debut, Integer.BYTES).getInt() & 0x7fffffff;
            return String.format("%06d", nombre % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Intervalle du code saisi, vide s'il est faux ou déjà utilisé (intervalle inférieur ou égal à dernier). */
    static OptionalLong verifier(byte[] cle, String saisi, long secondes, long dernier) {
        long actuel = pas(secondes);
        for (long p = Math.max(actuel - TOLERANCE, dernier + 1); p <= actuel + TOLERANCE; p++) {
            if (MessageDigest.isEqual(code(cle, p).getBytes(StandardCharsets.US_ASCII), saisi.getBytes(StandardCharsets.UTF_8))) {
                return OptionalLong.of(p);
            }
        }
        return OptionalLong.empty();
    }

    // --- Chiffrement de la clé dans la base ---

    static String chiffrer(byte[] cle, String secret) {
        byte[] iv = new byte[OCTETS_IV];
        HASARD.nextBytes(iv);
        byte[] chiffre = transformer(Cipher.ENCRYPT_MODE, cle, secret, iv);
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + chiffre.length).put(iv).put(chiffre).array());
    }

    /** @throws IllegalStateException si le secret de l'application a changé depuis. */
    static byte[] dechiffrer(String chiffre, String secret) {
        ByteBuffer tout = ByteBuffer.wrap(Base64.getDecoder().decode(chiffre));
        byte[] iv = new byte[OCTETS_IV];
        tout.get(iv);
        byte[] contenu = new byte[tout.remaining()];
        tout.get(contenu);
        return transformer(Cipher.DECRYPT_MODE, contenu, secret, iv);
    }

    private static byte[] transformer(int mode, byte[] contenu, String secret, byte[] iv) {
        try {
            byte[] cle = MessageDigest.getInstance("SHA-256").digest(("double-authentification:" + secret).getBytes(StandardCharsets.UTF_8));
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(mode, new SecretKeySpec(cle, "AES"), new GCMParameterSpec(BITS_CONTROLE, iv));
            return aes.doFinal(contenu);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Clé de double authentification illisible.", e);
        }
    }
}
