package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.UUID;

/** Contrôle et range un document envoyé : PDF ou photo, 5 Mo au plus. */
@Component
@RequiredArgsConstructor
class PieceDeposee {

    private static final Map<String, String> EXTENSIONS =
            Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo

    private final StorageService storageService;

    /** Chemin du fichier rangé. */
    String ranger(String dossier, MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (5 Mo).");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType().toLowerCase();
        if (!EXTENSIONS.containsKey(type)) {
            throw new RegleGestionException("Format non accepté : PDF, JPEG ou PNG uniquement.");
        }
        SignatureFichier.verifier(fichier, type);
        try {
            return storageService.sauvegarder(dossier, UUID.randomUUID() + EXTENSIONS.get(type), fichier.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
    }

    /** Nom d'origine, débarrassé de ce qui gênerait à l'enregistrement. */
    static String nomAffichable(String nomOriginal, String defaut) {
        String nom = nomOriginal == null || nomOriginal.isBlank() ? defaut : nomOriginal.replaceAll("[\\p{Cntrl}\"\\\\/]", "_");
        return nom.length() > 200 ? nom.substring(nom.length() - 200) : nom;
    }
}
