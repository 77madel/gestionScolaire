package com.gestionscolaire.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Écrit/lit les fichiers générés (PDF des cartes et bulletins) sur le disque,
 * sous app.storage.dir. Chemin relatif stocké en base (colonne fichier_pdf).
 */
@Service
@Slf4j
public class StorageService {

    @Value("${app.storage.dir}")
    private String storageDir;

    public String sauvegarder(String sousDossier, String nomFichier, byte[] contenu) {
        try {
            Path dossier = Paths.get(storageDir, sousDossier);
            Files.createDirectories(dossier);
            Path fichier = dossier.resolve(nomFichier);
            Files.write(fichier, contenu);
            return sousDossier + "/" + nomFichier;
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible d'écrire le fichier " + nomFichier, e);
        }
    }

    public byte[] lire(String cheminRelatif) {
        try {
            return Files.readAllBytes(Paths.get(storageDir, cheminRelatif));
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier " + cheminRelatif, e);
        }
    }

    /** Un fichier déjà absent, ou impossible à effacer, n'arrête pas le travail en cours. */
    public void effacer(String cheminRelatif) {
        try {
            Files.deleteIfExists(resoudre(cheminRelatif));
        } catch (IOException e) {
            log.warn("Fichier non effacé : {}", cheminRelatif, e);
        }
    }

    /** Résout un chemin relatif stocké en base (ex. "photos/xxx.jpg") en chemin absolu sur disque. */
    public Path resoudre(String cheminRelatif) {
        return Paths.get(storageDir, cheminRelatif);
    }
}
