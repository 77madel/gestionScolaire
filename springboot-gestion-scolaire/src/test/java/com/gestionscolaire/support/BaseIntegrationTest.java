package com.gestionscolaire.support;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Socle des tests d'intégration sur une vraie base PostgreSQL, migrée par Flyway (V1..Vn réels).
 *
 * Deux façons de fournir la base :
 * <ul>
 *   <li>par défaut, un conteneur PostgreSQL 16 démarré par Testcontainers (Docker requis) - c'est
 *       ce qui tourne en CI ;</li>
 *   <li>si la variable d'environnement {@code TEST_DB_URL} est définie (ex.
 *       {@code jdbc:postgresql://localhost:5432/gs_test}), cette base est utilisée à la place - pratique
 *       sur un poste sans Docker. {@code TEST_DB_USER}/{@code TEST_DB_PASSWORD} valent "postgres" par
 *       défaut. La base doit être vide ou ne contenir que ce jeu de test : Flyway la migre.</li>
 * </ul>
 * Le conteneur est partagé par toutes les classes de test (démarré une seule fois par JVM).
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class BaseIntegrationTest {

    private static PostgreSQLContainer<?> postgres;

    @DynamicPropertySource
    static void proprietesBase(DynamicPropertyRegistry registry) {
        String urlExterne = System.getenv("TEST_DB_URL");
        if (urlExterne != null && !urlExterne.isBlank()) {
            registry.add("spring.datasource.url", () -> urlExterne);
            registry.add("spring.datasource.username", () -> envOuDefaut("TEST_DB_USER", "postgres"));
            registry.add("spring.datasource.password", () -> envOuDefaut("TEST_DB_PASSWORD", "postgres"));
            return;
        }
        demarrerConteneurSiNecessaire();
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    private static synchronized void demarrerConteneurSiNecessaire() {
        if (postgres == null) {
            postgres = new PostgreSQLContainer<>("postgres:16")
                    .withDatabaseName("gestion_scolaire_test")
                    .withUsername("postgres")
                    .withPassword("postgres");
            postgres.start();
        }
    }

    private static String envOuDefaut(String nom, String defaut) {
        String valeur = System.getenv(nom);
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }
}
