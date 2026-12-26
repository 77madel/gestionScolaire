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
import java.util.Set;
import java.util.UUID;

/** Contrôle et range un document envoyé : PDF ou photo de 5 Mo au plus, ou manuscrit. */
@Component
@RequiredArgsConstructor
class PieceDeposee {

    private static final Map<String, String> EXTENSIONS =
            Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");

    private static final int MANUSCRIT_MO = 15;

    private final StorageService storageService;

    /** Chemin du fichier rangé. */
    String ranger(String dossier, MultipartFile fichier) {
        return ranger(dossier, fichier, 5, EXTENSIONS.keySet(), "PDF, JPEG ou PNG uniquement");
    }

    /** Un manuscrit ou un livre numérique : PDF seulement, plus lourd qu'une pièce de dossier. */
    String rangerManuscrit(String dossier, MultipartFile fichier) {
        return ranger(dossier, fichier, MANUSCRIT_MO, Set.of("application/pdf"), "PDF uniquement");
    }

    private String ranger(String dossier, MultipartFile fichier, int tailleMo, Set<String> types, String attendu) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > tailleMo * 1024L * 1024) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (" + tailleMo + " Mo).");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType().toLowerCase();
        if (!types.contains(type)) {
            throw new RegleGestionException("Format non accepté : " + attendu + ".");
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
