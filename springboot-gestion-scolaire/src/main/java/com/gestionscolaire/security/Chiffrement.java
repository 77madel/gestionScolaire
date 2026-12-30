package com.gestionscolaire.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Chiffre dans la base les textes les plus sensibles, avec une clé tirée de celle de l'application. */
@Component
@RequiredArgsConstructor
public class Chiffrement {

    private static final int OCTETS_IV = 12;
    private static final int BITS_CONTROLE = 128;
    private static final SecureRandom HASARD = new SecureRandom();

    private final CleApplication cleApplication;

    /** Null si le texte est vide. */
    public String chiffrer(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        byte[] iv = new byte[OCTETS_IV];
        HASARD.nextBytes(iv);
        byte[] chiffre = transformer(Cipher.ENCRYPT_MODE, texte.trim().getBytes(StandardCharsets.UTF_8), iv);
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + chiffre.length).put(iv).put(chiffre).array());
    }

    /** @throws IllegalStateException si la clé de l'application a changé depuis. */
    public String dechiffrer(String chiffre) {
        if (chiffre == null) {
            return null;
        }
        ByteBuffer tout = ByteBuffer.wrap(Base64.getDecoder().decode(chiffre));
        byte[] iv = new byte[OCTETS_IV];
        tout.get(iv);
        byte[] contenu = new byte[tout.remaining()];
        tout.get(contenu);
        return new String(transformer(Cipher.DECRYPT_MODE, contenu, iv), StandardCharsets.UTF_8);
    }

    private byte[] transformer(int mode, byte[] contenu, byte[] iv) {
        try {
            byte[] cle = MessageDigest.getInstance("SHA-256").digest(("textes-sensibles:" + cleApplication.valeur()).getBytes(StandardCharsets.UTF_8));
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(mode, new SecretKeySpec(cle, "AES"), new GCMParameterSpec(BITS_CONTROLE, iv));
            return aes.doFinal(contenu);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Texte chiffré illisible.", e);
        }
    }
}
