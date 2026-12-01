package com.gestionscolaire.backup;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie que la sauvegarde produit bien un fichier pg_dump non vide sur une vraie base
 * PostgreSQL (Testcontainers) - cf. "Sauvegarde &amp; reprise".
 *
 * Nécessite Docker en cours d'exécution sur la machine qui lance les tests.
 */
@SpringBootTest
@Testcontainers
class BackupServiceTest {

    private static final String DOSSIER_SAUVEGARDE_TEST = "./backups-test-" + System.currentTimeMillis();

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("gestion_scolaire_test")
            .withUsername("postgres")
            .withPassword("postgres");

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // BackupService se connecte directement avec ces propriétés (pg_dump, pas JDBC) :
        // elles doivent donc viser le même conteneur que celui migré par Flyway ci-dessus.
        registry.add("DB_HOST", postgres::getHost);
        registry.add("DB_PORT", () -> postgres.getMappedPort(5432));
        registry.add("DB_NAME", postgres::getDatabaseName);
        registry.add("DB_USER", postgres::getUsername);
        registry.add("DB_PASSWORD", postgres::getPassword);
        registry.add("app.backup.dir", () -> DOSSIER_SAUVEGARDE_TEST);
    }

    @Autowired
    private BackupService backupService;

    @AfterEach
    void nettoyer() throws IOException {
        Path dossier = Paths.get(DOSSIER_SAUVEGARDE_TEST);
        if (!Files.exists(dossier)) return;
        try (Stream<Path> fichiers = Files.walk(dossier)) {
            fichiers.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void creerSauvegarde_creeUnFichierDumpNonVideEtListable() throws IOException {
        var sauvegarde = backupService.creerSauvegarde();

        assertThat(sauvegarde.nomFichier()).endsWith(".dump");
        assertThat(sauvegarde.tailleOctets()).isGreaterThan(0);

        Path dossier = Paths.get(DOSSIER_SAUVEGARDE_TEST);
        Path dump = dossier.resolve(sauvegarde.nomFichier());
        assertThat(Files.exists(dump)).isTrue();
        assertThat(Files.size(dump)).isEqualTo(sauvegarde.tailleOctets());

        assertThat(backupService.lister()).extracting("nomFichier").contains(sauvegarde.nomFichier());

        byte[] contenu = backupService.lireSauvegarde(sauvegarde.nomFichier());
        assertThat(contenu.length).isEqualTo((int) sauvegarde.tailleOctets());
    }
}
