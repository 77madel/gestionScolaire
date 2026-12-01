package com.gestionscolaire.backup;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Sauvegarde quotidienne automatique de la base de données (pg_dump, format "custom" compressé)
 * avec rotation des sauvegardes au-delà de la durée de rétention - cf. "Sauvegarde &amp; reprise".
 * Procédure de restauration documentée dans docs/SAUVEGARDE_RESTAURATION.md.
 */
@Service
@Slf4j
public class BackupService {

    @Value("${app.backup.dir}")
    private String backupDir;

    @Value("${app.backup.retention-jours}")
    private int retentionJours;

    @Value("${app.backup.pg-dump-path}")
    private String pgDumpPath;

    @Value("${DB_HOST:localhost}")
    private String dbHost;

    @Value("${DB_PORT:5432}")
    private String dbPort;

    @Value("${DB_NAME:gestion_scolaire}")
    private String dbName;

    @Value("${DB_USER:postgres}")
    private String dbUser;

    @Value("${DB_PASSWORD:root}")
    private String dbPassword;

    /**
     * Lance pg_dump et écrit le résultat dans app.backup.dir. Le mot de passe est transmis via la
     * variable d'environnement PGPASSWORD du sous-processus (jamais en argument de ligne de commande,
     * qui serait visible par les autres processus de la machine).
     */
    public void executerSauvegarde() {
        Path dossier = Paths.get(backupDir);
        Path fichier = dossier.resolve(nomFichier());

        try {
            Files.createDirectories(dossier);

            ProcessBuilder pb = new ProcessBuilder(
                    pgDumpPath,
                    "--host=" + dbHost,
                    "--port=" + dbPort,
                    "--username=" + dbUser,
                    "--format=custom",
                    "--file=" + fichier.toAbsolutePath(),
                    dbName
            );
            pb.environment().put("PGPASSWORD", dbPassword);
            pb.redirectErrorStream(true);

            Process process = pb.start();
            String sortie = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean termine = process.waitFor(10, TimeUnit.MINUTES);

            if (!termine) {
                process.destroyForcibly();
                log.error("Sauvegarde de la base de données interrompue : délai de 10 minutes dépassé.");
                Files.deleteIfExists(fichier);
                return;
            }
            if (process.exitValue() != 0) {
                log.error("Échec de la sauvegarde de la base de données (code {}) : {}", process.exitValue(), sortie);
                Files.deleteIfExists(fichier);
                return;
            }

            log.info("Sauvegarde de la base de données créée : {} ({} ko)", fichier.getFileName(), Files.size(fichier) / 1024);
            nettoyerAnciennesSauvegardes(dossier);
        } catch (IOException e) {
            log.error("Erreur lors de la sauvegarde de la base de données", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Sauvegarde de la base de données interrompue", e);
        }
    }

    private String nomFichier() {
        String horodatage = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"));
        return "gestion_scolaire_" + horodatage + ".dump";
    }

    /** Supprime les sauvegardes plus anciennes que app.backup.retention-jours. */
    private void nettoyerAnciennesSauvegardes(Path dossier) {
        Instant limite = Instant.now().minus(retentionJours, ChronoUnit.DAYS);
        try (Stream<Path> fichiers = Files.list(dossier)) {
            fichiers.filter(p -> p.toString().endsWith(".dump"))
                    .filter(p -> estAnterieurA(p, limite))
                    .forEach(this::supprimerSansEchec);
        } catch (IOException e) {
            log.warn("Impossible de nettoyer les anciennes sauvegardes dans {}", dossier, e);
        }
    }

    private boolean estAnterieurA(Path fichier, Instant limite) {
        try {
            return Files.getLastModifiedTime(fichier).toInstant().isBefore(limite);
        } catch (IOException e) {
            return false;
        }
    }

    private void supprimerSansEchec(Path fichier) {
        try {
            Files.delete(fichier);
            log.info("Sauvegarde expirée supprimée : {}", fichier.getFileName());
        } catch (IOException e) {
            log.warn("Impossible de supprimer la sauvegarde expirée {}", fichier.getFileName(), e);
        }
    }
}
