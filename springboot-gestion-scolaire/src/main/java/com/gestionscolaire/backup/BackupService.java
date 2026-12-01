package com.gestionscolaire.backup;

import com.gestionscolaire.dto.SauvegardeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Sauvegarde quotidienne automatique de la base de données (pg_dump, format "custom" compressé)
 * avec rotation des sauvegardes au-delà de la durée de rétention - cf. "Sauvegarde &amp; reprise".
 * Procédure de restauration documentée dans docs/SAUVEGARDE_RESTAURATION.md.
 */
@Service
@Slf4j
public class BackupService {

    /** Seuls des noms de ce format sont acceptés en lecture/téléchargement - empêche toute traversée de chemin. */
    private static final Pattern NOM_FICHIER_VALIDE = Pattern.compile("^gestion_scolaire_[A-Za-z0-9_-]+\\.dump$");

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

    /** Déclenchée par le planificateur quotidien : n'interrompt jamais l'application en cas d'échec. */
    public void executerSauvegardePlanifiee() {
        try {
            SauvegardeDto sauvegarde = creerSauvegarde();
            log.info("Sauvegarde de la base de données créée : {} ({} ko)",
                    sauvegarde.nomFichier(), sauvegarde.tailleOctets() / 1024);
            nettoyerAnciennesSauvegardes();
        } catch (Exception e) {
            log.error("Échec de la sauvegarde quotidienne de la base de données", e);
        }
    }

    /**
     * Lance pg_dump et écrit le résultat dans app.backup.dir. Le mot de passe est transmis via la
     * variable d'environnement PGPASSWORD du sous-processus (jamais en argument de ligne de commande,
     * qui serait visible par les autres processus de la machine). Utilisée aussi bien par le job
     * planifié que par le déclenchement manuel depuis l'écran d'administration.
     */
    public SauvegardeDto creerSauvegarde() {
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
                Files.deleteIfExists(fichier);
                throw new RegleGestionException("Sauvegarde interrompue : délai de 10 minutes dépassé.");
            }
            if (process.exitValue() != 0) {
                Files.deleteIfExists(fichier);
                log.error("Échec de pg_dump (code {}) : {}", process.exitValue(), sortie);
                throw new RegleGestionException("La sauvegarde a échoué (pg_dump a renvoyé une erreur).");
            }

            return new SauvegardeDto(
                    fichier.getFileName().toString(),
                    dateCreationDe(fichier),
                    Files.size(fichier)
            );
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la sauvegarde de la base de données", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegleGestionException("Sauvegarde interrompue.");
        }
    }

    /** Liste les sauvegardes existantes, les plus récentes d'abord. */
    public List<SauvegardeDto> lister() {
        Path dossier = Paths.get(backupDir);
        if (!Files.exists(dossier)) {
            return List.of();
        }
        try (Stream<Path> fichiers = Files.list(dossier)) {
            return fichiers
                    .filter(p -> NOM_FICHIER_VALIDE.matcher(p.getFileName().toString()).matches())
                    .map(p -> new SauvegardeDto(p.getFileName().toString(), dateCreationDe(p), tailleOu0(p)))
                    .sorted(Comparator.comparing(SauvegardeDto::nomFichier).reversed())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lister les sauvegardes", e);
        }
    }

    /** Lit le contenu d'une sauvegarde pour téléchargement. Rejette tout nom hors du format attendu. */
    public byte[] lireSauvegarde(String nomFichier) {
        if (!NOM_FICHIER_VALIDE.matcher(nomFichier).matches()) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + nomFichier);
        }
        Path dossier = Paths.get(backupDir).toAbsolutePath().normalize();
        Path fichier = dossier.resolve(nomFichier).normalize();
        if (!fichier.getParent().equals(dossier) || !Files.exists(fichier)) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + nomFichier);
        }
        try {
            return Files.readAllBytes(fichier);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire la sauvegarde " + nomFichier, e);
        }
    }

    private String nomFichier() {
        String horodatage = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"));
        return "gestion_scolaire_" + horodatage + ".dump";
    }

    private LocalDateTime dateCreationDe(Path fichier) {
        try {
            return LocalDateTime.ofInstant(Files.getLastModifiedTime(fichier).toInstant(), ZoneId.systemDefault());
        } catch (IOException e) {
            return null;
        }
    }

    private long tailleOu0(Path fichier) {
        try {
            return Files.size(fichier);
        } catch (IOException e) {
            return 0L;
        }
    }

    /** Supprime les sauvegardes plus anciennes que app.backup.retention-jours. */
    private void nettoyerAnciennesSauvegardes() {
        Path dossier = Paths.get(backupDir);
        Instant limite = Instant.now().minus(retentionJours, ChronoUnit.DAYS);
        try (Stream<Path> fichiers = Files.list(dossier)) {
            fichiers.filter(p -> NOM_FICHIER_VALIDE.matcher(p.getFileName().toString()).matches())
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
