package com.gestionscolaire.fichier;

import com.gestionscolaire.exception.RegleGestionException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Vérifie que le contenu d'un fichier envoyé correspond au type qu'il annonce (étape 7) : le type
 * MIME vient du navigateur et se falsifie facilement, les premiers octets du fichier beaucoup moins.
 * Un fichier renommé (un exécutable appelé photo.png, par exemple) est donc refusé même si son
 * type déclaré fait partie des formats autorisés.
 */
public final class SignatureFichier {

    private static final int OCTETS_LUS = 12;

    private static final Map<String, Predicate<byte[]>> SIGNATURES = Map.of(
            "application/pdf", debut("%PDF-".getBytes()),
            "image/jpeg", debut(0xFF, 0xD8, 0xFF),
            "image/png", debut(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A),
            "image/webp", o -> commencePar(o, 0, "RIFF".getBytes()) && commencePar(o, 8, "WEBP".getBytes()),
            "application/msword", debut(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1),
            // Un .docx est une archive ZIP.
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", debut('P', 'K', 0x03, 0x04),
            // De même pour les classeurs et les présentations.
            "application/zip", debut('P', 'K', 0x03, 0x04),
            "video/mp4", o -> commencePar(o, 4, "ftyp".getBytes()),
            "video/quicktime", o -> commencePar(o, 4, "ftyp".getBytes()) || commencePar(o, 4, "moov".getBytes())
                    || commencePar(o, 4, "mdat".getBytes()) || commencePar(o, 4, "wide".getBytes()),
            "video/webm", debut(0x1A, 0x45, 0xDF, 0xA3));

    private SignatureFichier() {
    }

    /**
     * À appeler après le contrôle du type déclaré.
     *
     * @throws RegleGestionException si le contenu ne correspond pas au type déclaré, ou si ce type
     *         n'a pas de signature connue (un type autorisé doit toujours en avoir une ici).
     */
    public static void verifier(MultipartFile fichier, String typeDeclare) {
        Predicate<byte[]> signature = typeDeclare == null ? null : SIGNATURES.get(typeDeclare.toLowerCase(Locale.ROOT));
        if (signature == null) {
            throw new RegleGestionException("Format de fichier non pris en charge : " + typeDeclare + ".");
        }
        if (!signature.test(premiersOctets(fichier))) {
            throw new RegleGestionException(
                    "Le contenu du fichier ne correspond pas à son format annoncé (" + typeDeclare + ").");
        }
    }

    private static byte[] premiersOctets(MultipartFile fichier) {
        try (InputStream flux = fichier.getInputStream()) {
            return flux.readNBytes(OCTETS_LUS);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
    }

    private static Predicate<byte[]> debut(int... attendu) {
        byte[] octets = new byte[attendu.length];
        for (int i = 0; i < attendu.length; i++) {
            octets[i] = (byte) attendu[i];
        }
        return debut(octets);
    }

    private static Predicate<byte[]> debut(byte[] attendu) {
        return o -> commencePar(o, 0, attendu);
    }

    private static boolean commencePar(byte[] octets, int decalage, byte[] attendu) {
        if (octets.length < decalage + attendu.length) {
            return false;
        }
        for (int i = 0; i < attendu.length; i++) {
            if (octets[decalage + i] != attendu[i]) {
                return false;
            }
        }
        return true;
    }
}
