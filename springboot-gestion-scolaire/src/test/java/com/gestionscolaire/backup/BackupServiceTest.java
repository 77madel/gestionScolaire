package com.gestionscolaire.backup;

import com.gestionscolaire.dto.SauvegardeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vérifie la sauvegarde (base + fichiers) et la restauration sur une vraie base PostgreSQL
 * (Testcontainers) - cf. "Sauvegarde &amp; reprise". Nécessite Docker en cours d'exécution sur la
 * machine qui lance les tests.
 */
@SpringBootTest
// Ignoré (et non en échec) sur un poste sans Docker ; toujours exécuté en CI.
@Testcontainers(disabledWithoutDocker = true)
class BackupServiceTest {

    private static final String DOSSIER_SAUVEGARDE_TEST = "./backups-test-" + System.currentTimeMillis();
    private static final String DOSSIER_STORAGE_TEST = "./target/storage-sauvegarde-test";

    // 17 : les outils pg_dump et pg_restore de GitHub et des postes sont au moins de cette version, et
    // leurs sauvegardes ne se restaurent pas dans un serveur plus ancien.
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17")
            .withDatabaseName("gestion_scolaire_test")
            .withUsername("postgres")
            .withPassword("postgres");

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // BackupService se connecte directement avec ces propriétés (pg_dump/pg_restore, pas
        // JDBC) : elles doivent donc viser le même conteneur que celui migré par Flyway.
        registry.add("DB_HOST", postgres::getHost);
        registry.add("DB_PORT", () -> postgres.getMappedPort(5432));
        registry.add("DB_NAME", postgres::getDatabaseName);
        registry.add("DB_USER", postgres::getUsername);
        registry.add("DB_PASSWORD", postgres::getPassword);
        registry.add("app.backup.dir", () -> DOSSIER_SAUVEGARDE_TEST);
        // Dossier propre à cette classe : celui des autres tests peut déjà contenir des fichiers.
        registry.add("app.storage.dir", () -> DOSSIER_STORAGE_TEST);
    }

    @Autowired
    private BackupService backupService;

    @AfterEach
    void nettoyer() throws IOException {
        supprimerRecursivement(Paths.get(DOSSIER_SAUVEGARDE_TEST));
        supprimerRecursivement(Paths.get(DOSSIER_STORAGE_TEST));
        // restaurerFichiers() déplace storage-sauvegarde-test vers storage-sauvegarde-test_avant_restauration_<horodatage>.
        Path parent = Paths.get(DOSSIER_STORAGE_TEST).toAbsolutePath().getParent();
        if (parent != null && Files.exists(parent)) {
            try (Stream<Path> enfants = Files.list(parent)) {
                enfants.filter(p -> p.getFileName().toString().startsWith("storage-sauvegarde-test_avant_restauration_"))
                        .forEach(this::supprimerRecursivementSansEchec);
            }
        }
    }

    private void supprimerRecursivement(Path dossier) throws IOException {
        if (!Files.exists(dossier)) return;
        try (Stream<Path> fichiers = Files.walk(dossier)) {
            fichiers.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    private void supprimerRecursivementSansEchec(Path dossier) {
        try {
            supprimerRecursivement(dossier);
        } catch (IOException ignored) {
            // nettoyage best-effort entre les tests
        }
    }

    @Test
    void creerSauvegarde_sansFichiers_reussitQuandMeme_fichiersIndisponibles() {
        var sauvegarde = backupService.creerSauvegarde();

        assertThat(sauvegarde.baseDisponible()).isTrue();
        assertThat(sauvegarde.tailleBaseOctets()).isGreaterThan(0);
        assertThat(sauvegarde.fichiersDisponibles()).isFalse();
        assertThat(sauvegarde.tailleFichiersOctets()).isNull();

        byte[] contenu = backupService.lireSauvegarde(sauvegarde.nomFichierBase());
        assertThat(contenu.length).isEqualTo((int) sauvegarde.tailleBaseOctets());
    }

    @Test
    void creerSauvegarde_deuxDansLaMemeSeconde_neSEcrasentPas() {
        assertThat(backupService.creerSauvegarde().horodatage()).isNotEqualTo(backupService.creerSauvegarde().horodatage());
        assertThat(backupService.lister()).hasSize(2);
    }

    @Test
    void creerSauvegarde_avecFichiers_creeAussiUneArchiveNonVide() throws IOException {
        Path storage = Paths.get(DOSSIER_STORAGE_TEST, "photos");
        Files.createDirectories(storage);
        Files.writeString(storage.resolve("eleve.jpg"), "contenu-test-photo");

        var sauvegarde = backupService.creerSauvegarde();

        assertThat(sauvegarde.fichiersDisponibles()).isTrue();
        assertThat(sauvegarde.tailleFichiersOctets()).isGreaterThan(0);

        Path archive = backupService.resoudreArchiveFichiers(sauvegarde.nomFichierArchive());
        assertThat(Files.exists(archive)).isTrue();
    }

    @Test
    void lister_regroupeParHorodatage_compatibleAvecDumpSeulZipOrphelinEtPaire() throws IOException {
        Path dossier = Paths.get(DOSSIER_SAUVEGARDE_TEST);
        Files.createDirectories(dossier);
        // Dump seul : sauvegarde "historique" d'avant l'archivage des fichiers.
        Files.writeString(dossier.resolve("gestion_scolaire_2020-01-01_000000.dump"), "x");
        // Archive orpheline : le dump a par exemple déjà été nettoyé par la rétention.
        Files.writeString(dossier.resolve("gestion_scolaire_2020-02-02_000000_fichiers.zip"), "x");

        var sauvegarde = backupService.creerSauvegarde(); // paire complète

        var sauvegardes = backupService.lister();

        assertThat(sauvegardes).hasSize(3);
        var paire = sauvegardes.stream().filter(s -> s.horodatage().equals(sauvegarde.horodatage())).findFirst().orElseThrow();
        assertThat(paire.baseDisponible()).isTrue();

        var dumpSeul = sauvegardes.stream().filter(s -> s.horodatage().equals("2020-01-01_000000")).findFirst().orElseThrow();
        assertThat(dumpSeul.baseDisponible()).isTrue();
        assertThat(dumpSeul.fichiersDisponibles()).isFalse();

        var zipOrphelin = sauvegardes.stream().filter(s -> s.horodatage().equals("2020-02-02_000000")).findFirst().orElseThrow();
        assertThat(zipOrphelin.baseDisponible()).isFalse();
        assertThat(zipOrphelin.fichiersDisponibles()).isTrue();
    }

    @Test
    void restaurer_rejetteConfirmationIncorrecte_etNeCreeAucunSnapshot() {
        var sauvegarde = backupService.creerSauvegarde();
        int nombreAvant = backupService.lister().size();

        assertThatThrownBy(() -> backupService.restaurer(sauvegarde.horodatage(), "mauvaise-confirmation"))
                .isInstanceOf(RegleGestionException.class);

        assertThat(backupService.lister()).hasSize(nombreAvant);
    }

    @Test
    void restaurer_rejetteHorodatageInvalideOuInexistant() {
        assertThatThrownBy(() -> backupService.restaurer("../../etc/passwd", "RESTAURER"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> backupService.restaurer("2099-12-31_235959", "RESTAURER"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DirtiesContext
    void restaurer_restaureBaseEtFichiers_apresConfirmation() throws Exception {
        UUID idTemoin = UUID.randomUUID();
        Path storage = Paths.get(DOSSIER_STORAGE_TEST);
        Files.createDirectories(storage);
        Files.writeString(storage.resolve("avant-restauration.txt"), "etat-sauvegarde");

        var sauvegarde = backupService.creerSauvegarde();

        // Mutation après la sauvegarde : une ligne en plus en base, un fichier modifié sur disque.
        try (Connection connexion = connexionDirecte()) {
            try (PreparedStatement insert = connexion.prepareStatement(
                    "INSERT INTO etablissement (id, nom, profil) VALUES (?, 'École test restauration', 'SECONDAIRE')")) {
                insert.setObject(1, idTemoin);
                insert.executeUpdate();
            }
        }
        Files.writeString(storage.resolve("avant-restauration.txt"), "etat-modifie-apres-sauvegarde");

        var resultat = backupService.restaurer(sauvegarde.horodatage(), "RESTAURER");

        assertThat(resultat.succes()).isTrue();
        assertThat(resultat.horodatageSauvegardeSecurite()).isNotBlank();
        // Un nouveau snapshot de sécurité a bien été créé avant d'écraser quoi que ce soit.
        assertThat(backupService.lister()).extracting(SauvegardeDto::horodatage)
                .contains(resultat.horodatageSauvegardeSecurite());

        try (Connection connexion = connexionDirecte()) {
            try (PreparedStatement verif = connexion.prepareStatement("SELECT 1 FROM etablissement WHERE id = ?")) {
                verif.setObject(1, idTemoin);
                try (ResultSet resultSet = verif.executeQuery()) {
                    assertThat(resultSet.next()).isFalse(); // revenu à l'état d'avant la mutation
                }
            }
        }
        assertThat(Files.readString(storage.resolve("avant-restauration.txt"))).isEqualTo("etat-sauvegarde");
    }

    private Connection connexionDirecte() throws java.sql.SQLException {
        // Connexion JDBC directe au conteneur Testcontainers : le DataSource géré par Spring est
        // fermé par restaurer() (cf. BackupService.fermerPoolConnexions), donc inutilisable ici.
        return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }
}
