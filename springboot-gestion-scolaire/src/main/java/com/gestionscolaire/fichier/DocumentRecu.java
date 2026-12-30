package com.gestionscolaire.fichier;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.storage.StorageService;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.UUID;

/** Papier numérisé envoyé par le navigateur : PDF, JPEG ou PNG de 5 Mo au plus. */
public final class DocumentRecu {

    private static final long TAILLE_MAX = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");

    private DocumentRecu() {
    }

    /** Le garde dans ce dossier et rend son chemin. */
    public static String garder(StorageService stockage, String dossier, MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Le fichier est vide.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le fichier dépasse 5 Mo.");
        }
        String extension = fichier.getContentType() == null ? null : EXTENSIONS.get(fichier.getContentType().toLowerCase());
        if (extension == null) {
            throw new RegleGestionException("Envoyez un PDF, une image JPEG ou PNG.");
        }
        SignatureFichier.verifier(fichier, fichier.getContentType());
        try {
            return stockage.sauvegarder(dossier, UUID.randomUUID() + extension, fichier.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
    }

    /** Nom d'origine, sans dossier, à la bonne longueur. */
    public static String nom(MultipartFile fichier) {
        String nom = fichier.getOriginalFilename() == null ? "document" : fichier.getOriginalFilename().replaceAll(".*[/\\\\]", "").replaceAll("[\\p{Cntrl}\"]", "");
        return nom.length() > 200 ? nom.substring(nom.length() - 200) : nom;
    }
}
