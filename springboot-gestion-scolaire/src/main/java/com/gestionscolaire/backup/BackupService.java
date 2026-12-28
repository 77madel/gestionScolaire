package com.gestionscolaire.backup;

import java.util.UUID;
import java.util.Optional;
import java.util.ArrayList;
import java.sql.Statement;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.sql.DriverManager;
import java.sql.Connection;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gestionscolaire.dto.RestaurationResultDto;
import com.gestionscolaire.dto.SauvegardeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Sauvegarde quotidienne automatique de la base de données (pg_dump, format "custom" compressé)
 * ET des fichiers générés (app.storage.dir : photos, cartes, logos, maquettes de bulletin),
 * avec rotation des sauvegardes au-delà de la durée de rétention - cf. "Sauvegarde &amp; reprise".
 * Les deux parties d'une même sauvegarde partagent un horodatage commun. Restauration disponible
 * via restaurer() (déclenchée depuis l'écran SUPER_ADMIN) ; procédure manuelle de secours
 * documentée dans docs/SAUVEGARDE_RESTAURATION.md.
 */
@Service
@Slf4j
public class BackupService {

    private static final String MOT_CONFIRMATION_RESTAURATION = "RESTAURER";

    /** Noms de fichiers acceptés en lecture - empêche toute traversée de chemin. */
    private static final Pattern NOM_DUMP_VALIDE = Pattern.compile("^gestion_scolaire_([A-Za-z0-9_-]+)\\.dump$");
    private static final Pattern NOM_ARCHIVE_VALIDE = Pattern.compile("^gestion_scolaire_([A-Za-z0-9_-]+)_fichiers\\.zip$");
    private static final Pattern HORODATAGE_VALIDE = Pattern.compile("^[A-Za-z0-9_-]+$");

    private final DataSource dataSource;

    public BackupService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Value("${app.backup.dir}")
    private String backupDir;

    @Value("${app.backup.retention-jours}")
    private int retentionJours;

    @Value("${app.backup.pg-dump-path}")
    private String pgDumpPath;

    @Value("${app.backup.pg-restore-path}")
    private String pgRestorePath;

    @Value("${app.backup.restart-after-restore}")
    private boolean restartAfterRestore;

    @Value("${app.storage.dir}")
    private String storageDir;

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
            log.info("Sauvegarde créée : {} (base {} ko, fichiers {})",
                    sauvegarde.horodatage(), sauvegarde.tailleBaseOctets() / 1024,
                    sauvegarde.fichiersDisponibles() ? (sauvegarde.tailleFichiersOctets() / 1024) + " ko" : "absents");
            nettoyerAnciennesSauvegardes();
        } catch (Exception e) {
            log.error("Échec de la sauvegarde quotidienne", e);
        }
    }

    /**
     * Sauvegarde la base (pg_dump) puis les fichiers (zip de app.storage.dir), sous un même
     * horodatage. Utilisée aussi bien par le job planifié que par le déclenchement manuel depuis
     * l'écran d'administration, et comme filet de sécurité automatique juste avant une restauration.
     */
    public SauvegardeDto creerSauvegarde() {
        LocalDateTime debut = LocalDateTime.now();
        try {
            SauvegardeDto sauvegarde = sauvegarder();
            boolean complete = sauvegarde.fichiersDisponibles() || !Files.exists(Paths.get(storageDir));
            noter(ExecutionSauvegarde.Type.SAUVEGARDE, debut, true, complete ? "Base et fichiers sauvegardés." : "Base sauvegardée, sans les fichiers.");
            return sauvegarde;
        } catch (RuntimeException e) {
            noter(ExecutionSauvegarde.Type.SAUVEGARDE, debut, false, String.valueOf(e.getMessage()));
            throw e;
        }
    }

    private SauvegardeDto sauvegarder() {
        String horodatage = genererHorodatage();
        Path dossier = Paths.get(backupDir);
        try {
            Files.createDirectories(dossier);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de créer le répertoire de sauvegarde", e);
        }

        Path fichierDump = dossier.resolve(nomFichierDump(horodatage));
        lancerPgDump(fichierDump);

        Path fichierArchive = null;
        try {
            fichierArchive = creerArchiveFichiers(horodatage, dossier);
        } catch (Exception e) {
            // Le dump a réussi : ne jamais faire échouer toute la sauvegarde pour un souci côté
            // fichiers, sinon la fiabilité de la sauvegarde nocturne de la base en pâtirait.
            log.error("Échec de l'archivage des fichiers pour la sauvegarde {} (la base est sauvegardée quand même)",
                    horodatage, e);
        }

        return construireDto(horodatage, fichierDump, fichierArchive);
    }

    private void lancerPgDump(Path fichier) {
        try {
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
        } catch (IOException e) {
            throw new UncheckedIOException("Erreur lors de la sauvegarde de la base de données", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegleGestionException("Sauvegarde interrompue.");
        }
    }

    /** Zippe app.storage.dir en flux (jamais chargé entier en mémoire) - storage/ peut grossir sans limite. */
    private Path creerArchiveFichiers(String horodatage, Path dossierSauvegardes) throws IOException {
        Path racine = Paths.get(storageDir);
        if (!Files.exists(racine)) {
            return null;
        }
        try (Stream<Path> fichiers = Files.walk(racine)) {
            if (fichiers.noneMatch(Files::isRegularFile)) {
                return null;
            }
        }

        Path archive = dossierSauvegardes.resolve(nomFichierArchive(horodatage));
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(archive));
             Stream<Path> fichiers = Files.walk(racine)) {
            for (Path fichier : fichiers.filter(Files::isRegularFile).toList()) {
                String nomEntree = racine.relativize(fichier).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(nomEntree));
                Files.copy(fichier, zos);
                zos.closeEntry();
            }
        } catch (IOException e) {
            Files.deleteIfExists(archive);
            throw e;
        }
        return archive;
    }

    /** Liste les sauvegardes existantes, regroupées par horodatage, les plus récentes d'abord. */
    public List<SauvegardeDto> lister() {
        Path dossier = Paths.get(backupDir);
        if (!Files.exists(dossier)) {
            return List.of();
        }
        Map<String, Path> dumps = new HashMap<>();
        Map<String, Path> archives = new HashMap<>();
        try (Stream<Path> fichiers = Files.list(dossier)) {
            for (Path p : fichiers.toList()) {
                String nom = p.getFileName().toString();
                Matcher mDump = NOM_DUMP_VALIDE.matcher(nom);
                if (mDump.matches()) {
                    dumps.put(mDump.group(1), p);
                    continue;
                }
                Matcher mArchive = NOM_ARCHIVE_VALIDE.matcher(nom);
                if (mArchive.matches()) {
                    archives.put(mArchive.group(1), p);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lister les sauvegardes", e);
        }

        Map<String, SauvegardeDto> parHorodatage = new HashMap<>();
        for (String horodatage : dumps.keySet()) {
            parHorodatage.put(horodatage, construireDto(horodatage, dumps.get(horodatage), archives.get(horodatage)));
        }
        // Archive orpheline (dump absent, ex. nettoyage partiel) : on la garde visible quand même.
        for (String horodatage : archives.keySet()) {
            parHorodatage.putIfAbsent(horodatage, construireDto(horodatage, null, archives.get(horodatage)));
        }

        return parHorodatage.values().stream()
                .sorted(Comparator.comparing(SauvegardeDto::horodatage).reversed())
                .toList();
    }

    private SauvegardeDto construireDto(String horodatage, Path dump, Path archive) {
        boolean baseDisponible = dump != null && Files.exists(dump);
        boolean fichiersDisponibles = archive != null && Files.exists(archive);
        LocalDateTime dateCreation = dateCreationDe(baseDisponible ? dump : archive);
        return new SauvegardeDto(
                horodatage,
                dateCreation,
                baseDisponible,
                baseDisponible ? tailleOu0(dump) : 0L,
                baseDisponible ? dump.getFileName().toString() : null,
                fichiersDisponibles,
                fichiersDisponibles ? tailleOu0(archive) : null,
                fichiersDisponibles ? archive.getFileName().toString() : null
        );
    }

    /** Lit le contenu du dump d'une sauvegarde pour téléchargement. Rejette tout nom hors du format attendu. */
    public byte[] lireSauvegarde(String nomFichier) {
        Path fichier = resoudreDansDossierSauvegardes(nomFichier, NOM_DUMP_VALIDE);
        try {
            return Files.readAllBytes(fichier);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire la sauvegarde " + nomFichier, e);
        }
    }

    /** Résout l'archive de fichiers d'une sauvegarde pour téléchargement en flux (jamais en mémoire). */
    public Path resoudreArchiveFichiers(String nomFichierArchive) {
        return resoudreDansDossierSauvegardes(nomFichierArchive, NOM_ARCHIVE_VALIDE);
    }

    private Path resoudreDansDossierSauvegardes(String nomFichier, Pattern motif) {
        if (!motif.matcher(nomFichier).matches()) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + nomFichier);
        }
        Path dossier = Paths.get(backupDir).toAbsolutePath().normalize();
        Path fichier = dossier.resolve(nomFichier).normalize();
        if (!fichier.getParent().equals(dossier) || !Files.exists(fichier)) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + nomFichier);
        }
        return fichier;
    }

    /**
     * Restaure la base et les fichiers d'une sauvegarde donnée. Toujours précédée d'un snapshot
     * de sécurité automatique de l'état actuel (filet de rattrapage si le mauvais horodatage est
     * choisi). Ferme le pool de connexions avant pg_restore (des connexions ouvertes peuvent
     * bloquer le DROP TABLE de --clean --if-exists), puis planifie l'arrêt de l'application pour
     * repartir sur un état propre (redémarrage automatique sous Docker/superviseur, manuel sinon).
     */
    public RestaurationResultDto restaurer(String horodatage, String confirmation) {
        if (!HORODATAGE_VALIDE.matcher(horodatage == null ? "" : horodatage).matches()) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + horodatage);
        }
        if (!MOT_CONFIRMATION_RESTAURATION.equals(confirmation)) {
            throw new RegleGestionException("Confirmation invalide : tapez " + MOT_CONFIRMATION_RESTAURATION + " pour confirmer.");
        }

        Path dossier = Paths.get(backupDir);
        Path dumpCible = dossier.resolve(nomFichierDump(horodatage));
        if (!Files.exists(dumpCible)) {
            throw new ResourceNotFoundException("Sauvegarde introuvable : " + horodatage);
        }
        Path archiveCible = dossier.resolve(nomFichierArchive(horodatage));
        boolean archiveDisponible = Files.exists(archiveCible);

        SauvegardeDto securite = creerSauvegarde();

        fermerPoolConnexions();

        try {
            lancerPgRestore(dumpCible, dbName, "--clean", "--if-exists");
        } catch (RegleGestionException e) {
            planifierRedemarrageSiActive();
            return new RestaurationResultDto(false,
                    e.getMessage() + " Sauvegarde de sécurité disponible : " + securite.horodatage()
                            + " (procédure manuelle dans docs/SAUVEGARDE_RESTAURATION.md).",
                    securite.horodatage(), restartAfterRestore);
        }

        if (archiveDisponible) {
            try {
                restaurerFichiers(archiveCible);
            } catch (IOException e) {
                log.error("Base restaurée mais échec de la restauration des fichiers pour {}", horodatage, e);
                planifierRedemarrageSiActive();
                return new RestaurationResultDto(false,
                        "La base a été restaurée, mais la restauration des fichiers a échoué : " + e.getMessage()
                                + " Sauvegarde de sécurité disponible : " + securite.horodatage() + ".",
                        securite.horodatage(), restartAfterRestore);
            }
        }

        planifierRedemarrageSiActive();
        return new RestaurationResultDto(true,
                "Restauration effectuée (base" + (archiveDisponible ? " et fichiers" : "") + "). "
                        + "Sauvegarde de sécurité de l'état précédent : " + securite.horodatage() + ".",
                securite.horodatage(), restartAfterRestore);
    }

    // --- Suivi et restauration de test ---

    /** Dernière exécution de ce type, réussie ou non. */
    public Optional<ExecutionSauvegarde> derniere(ExecutionSauvegarde.Type type) {
        return new JdbcTemplate(dataSource).query("SELECT debut, fin, reussie, message FROM execution_sauvegarde WHERE type = ? ORDER BY debut DESC LIMIT 1",
                (r, i) -> new ExecutionSauvegarde(type, r.getTimestamp(1).toLocalDateTime(), r.getTimestamp(2).toLocalDateTime(), r.getBoolean(3), r.getString(4)), type.name())
                .stream().findFirst();
    }

    /** Un suivi impossible à écrire ne fait jamais échouer une sauvegarde. */
    private void noter(ExecutionSauvegarde.Type type, LocalDateTime debut, boolean reussie, String message) {
        try {
            new JdbcTemplate(dataSource).update("INSERT INTO execution_sauvegarde (type, debut, fin, reussie, message) VALUES (?, ?, ?, ?, ?)",
                    type.name(), debut, LocalDateTime.now(), reussie, message.substring(0, Math.min(message.length(), 500)));
        } catch (RuntimeException e) {
            log.warn("Résultat de la sauvegarde non enregistré", e);
        }
    }

    /**
     * Restaure la sauvegarde dans une base temporaire, la relit, puis supprime cette base : les données de
     * l'application ne sont ni lues ni modifiées.
     */
    public ExecutionSauvegarde testerRestauration(String horodatage) {
        Path dump = resoudreDansDossierSauvegardes(nomFichierDump(horodatage), NOM_DUMP_VALIDE);
        LocalDateTime debut = LocalDateTime.now();
        // Nom fabriqué ici : la seule base que cette méthode crée, et la seule qu'elle supprime.
        String essai = "doniso_essai_" + UUID.randomUUID().toString().replace("-", "");
        boolean creee = false;
        boolean reussie = false;
        String message;
        try {
            executerHorsTransaction("CREATE DATABASE " + essai);
            creee = true;
            lancerPgRestore(dump, essai, "--no-owner", "--no-privileges");
            message = relire(essai);
            reussie = true;
        } catch (RegleGestionException e) {
            message = e.getMessage();
        } catch (SQLException e) {
            log.error("Échec de la restauration de test de {}", horodatage, e);
            message = creee ? "La base restaurée n'a pas pu être relue." : "La base temporaire n'a pas pu être créée : le compte de la base n'en a peut-être pas le droit.";
        } finally {
            if (creee) {
                try {
                    executerHorsTransaction("DROP DATABASE IF EXISTS " + essai);
                } catch (SQLException e) {
                    log.error("Base temporaire {} à supprimer à la main", essai, e);
                }
            }
        }
        noter(ExecutionSauvegarde.Type.TEST_RESTAURATION, debut, reussie, message);
        return new ExecutionSauvegarde(ExecutionSauvegarde.Type.TEST_RESTAURATION, debut, LocalDateTime.now(), reussie, message);
    }

    private void executerHorsTransaction(String sql) throws SQLException {
        try (Connection connexion = dataSource.getConnection(); Statement ordre = connexion.createStatement()) {
            ordre.execute(sql);
        }
    }

    private String relire(String base) throws SQLException {
        String url;
        try (Connection connexion = dataSource.getConnection()) {
            url = connexion.getMetaData().getURL().replaceFirst("/" + Pattern.quote(dbName) + "(?=\\?|$)", "/" + base);
        }
        try (Connection connexion = DriverManager.getConnection(url, dbUser, dbPassword); Statement ordre = connexion.createStatement();
             ResultSet r = ordre.executeQuery("SELECT current_database(), (SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'), "
                     + "(SELECT count(*) FROM etablissement), (SELECT count(*) FROM utilisateur)")) {
            r.next();
            if (!base.equals(r.getString(1)) || r.getLong(2) == 0) {
                throw new RegleGestionException("La base restaurée est vide.");
            }
            return r.getLong(2) + " tables, " + r.getLong(3) + " établissement(s) et " + r.getLong(4) + " compte(s) relus.";
        }
    }

    private void fermerPoolConnexions() {
        if (dataSource instanceof HikariDataSource hikari && !hikari.isClosed()) {
            hikari.close();
        }
    }

    private void lancerPgRestore(Path dump, String base, String... options) {
        try {
            List<String> commande = new ArrayList<>(List.of(pgRestorePath, "--host=" + dbHost, "--port=" + dbPort, "--username=" + dbUser, "--dbname=" + base));
            commande.addAll(List.of(options));
            commande.add(dump.toAbsolutePath().toString());
            ProcessBuilder pb = new ProcessBuilder(commande);
            pb.environment().put("PGPASSWORD", dbPassword);
            pb.redirectErrorStream(true);

            Process process = pb.start();
            String sortie = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean termine = process.waitFor(10, TimeUnit.MINUTES);

            if (!termine) {
                process.destroyForcibly();
                throw new RegleGestionException("Restauration interrompue : délai de 10 minutes dépassé.");
            }
            if (process.exitValue() != 0) {
                log.error("Échec de pg_restore (code {}) : {}", process.exitValue(), sortie);
                throw new RegleGestionException("La restauration de la base a échoué (pg_restore a renvoyé une erreur).");
            }
        } catch (IOException e) {
            throw new RegleGestionException("Erreur lors de la restauration de la base de données : " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegleGestionException("Restauration interrompue.");
        }
    }

    /** Déplace (jamais supprime) storage/ actuel avant d'extraire l'archive à sa place - garde anti Zip-Slip incluse. */
    private void restaurerFichiers(Path archive) throws IOException {
        Path racine = Paths.get(storageDir);
        if (Files.exists(racine)) {
            String horodatageActuel = genererHorodatage();
            Path sauvegardeLocale = racine.resolveSibling(racine.getFileName() + "_avant_restauration_" + horodatageActuel);
            Files.move(racine, sauvegardeLocale);
        }
        Files.createDirectories(racine);
        // Absolu + normalisé : storageDir est typiquement relatif ("./storage"), et Path ne
        // retire le "." qu'au normalize() - sans ceci, startsWith() ci-dessous rejette à tort
        // toute entrée légitime (comparaison entre un chemin normalisé et un racine qui ne l'est pas).
        Path racineNormalisee = racine.toAbsolutePath().normalize();

        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entree;
            while ((entree = zis.getNextEntry()) != null) {
                Path cible = racineNormalisee.resolve(entree.getName()).normalize();
                if (!cible.startsWith(racineNormalisee)) {
                    throw new IOException("Entrée d'archive invalide (hors de storage/) : " + entree.getName());
                }
                if (entree.isDirectory()) {
                    Files.createDirectories(cible);
                } else {
                    Files.createDirectories(cible.getParent());
                    Files.copy(zis, cible);
                }
                zis.closeEntry();
            }
        }
    }

    private void planifierRedemarrageSiActive() {
        if (!restartAfterRestore) {
            return;
        }
        ScheduledExecutorService executeur = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "redemarrage-apres-restauration");
            t.setDaemon(true);
            return t;
        });
        executeur.schedule(() -> System.exit(0), 2, TimeUnit.SECONDS);
    }

    /**
     * Jamais celui d'une sauvegarde existante : deux dans la même seconde écraseraient la première. Pendant
     * une restauration, la sauvegarde de sécurité remplacerait ainsi celle que l'on restaure.
     */
    private String genererHorodatage() {
        LocalDateTime instant = LocalDateTime.now();
        while (true) {
            String horodatage = instant.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"));
            if (Files.notExists(Paths.get(backupDir, nomFichierDump(horodatage))) && Files.notExists(Paths.get(backupDir, nomFichierArchive(horodatage)))) {
                return horodatage;
            }
            instant = instant.plusSeconds(1);
        }
    }

    private String nomFichierDump(String horodatage) {
        return "gestion_scolaire_" + horodatage + ".dump";
    }

    private String nomFichierArchive(String horodatage) {
        return "gestion_scolaire_" + horodatage + "_fichiers.zip";
    }

    private LocalDateTime dateCreationDe(Path fichier) {
        if (fichier == null) {
            return null;
        }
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

    /** Supprime les sauvegardes (base + fichiers) plus anciennes que app.backup.retention-jours. */
    private void nettoyerAnciennesSauvegardes() {
        Path dossier = Paths.get(backupDir);
        Instant limite = Instant.now().minus(retentionJours, ChronoUnit.DAYS);
        try (Stream<Path> fichiers = Files.list(dossier)) {
            fichiers.filter(p -> NOM_DUMP_VALIDE.matcher(p.getFileName().toString()).matches()
                            || NOM_ARCHIVE_VALIDE.matcher(p.getFileName().toString()).matches())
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
