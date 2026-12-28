package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Contrôle et range un document envoyé : PDF ou photo de 5 Mo au plus, ou manuscrit. */
@Slf4j
@Component
@RequiredArgsConstructor
class PieceDeposee {

    private static final Map<String, String> EXTENSIONS =
            Map.of("application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");

    private static final int MANUSCRIT_MO = 15;

    /** Documents de cours, par extension : tous les navigateurs n'annoncent pas le type d'un fichier Office. */
    private static final Map<String, String> TYPES_COURS = Map.of("pdf", "application/pdf", "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png",
            "docx", "application/zip", "xlsx", "application/zip", "pptx", "application/zip");

    private final StorageService storageService;

    /** Chemin du fichier rangé. */
    String ranger(String dossier, MultipartFile fichier) {
        return ranger(dossier, fichier, 5, EXTENSIONS.keySet(), "PDF, JPEG ou PNG uniquement");
    }

    /** Le fichier disparaît seulement si la transaction en cours est bien enregistrée. */
    void effacer(String chemin) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.deleteIfExists(storageService.resoudre(chemin));
                } catch (IOException e) {
                    log.warn("Fichier non effacé : {}", chemin, e);
                }
            }
        });
    }

    /** Un manuscrit ou un livre numérique : PDF seulement, plus lourd qu'une pièce de dossier. */
    String rangerManuscrit(String dossier, MultipartFile fichier) {
        return ranger(dossier, fichier, MANUSCRIT_MO, Set.of("application/pdf"), "PDF uniquement");
    }

    record FichierCours(String chemin, String nom, int poids, String empreinte) {
    }

    /** Document de cours ou travail d'étudiant, allégé quand c'est possible (EF-CRS-06). */
    FichierCours rangerPourCours(String dossier, MultipartFile fichier, int tailleMo) {
        verifierTaille(fichier, tailleMo);
        String nom = nomAffichable(fichier.getOriginalFilename(), "document");
        String extension = nom.substring(nom.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String type = TYPES_COURS.get(extension);
        if (type == null) {
            throw new RegleGestionException("Format non accepté : PDF, Word (docx), Excel (xlsx), PowerPoint (pptx), JPEG ou PNG uniquement.");
        }
        SignatureFichier.verifier(fichier, type);
        try {
            byte[] octets = AllegementFichier.alleger(type, fichier.getBytes());
            String empreinte = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
            return new FichierCours(storageService.sauvegarder(dossier, UUID.randomUUID() + "." + extension, octets), nom, octets.length, empreinte);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void verifierTaille(MultipartFile fichier, int tailleMo) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > tailleMo * 1024L * 1024) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (" + tailleMo + " Mo).");
        }
    }

    private String ranger(String dossier, MultipartFile fichier, int tailleMo, Set<String> types, String attendu) {
        verifierTaille(fichier, tailleMo);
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
