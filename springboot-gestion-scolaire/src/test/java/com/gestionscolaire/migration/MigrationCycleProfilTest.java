package com.gestionscolaire.migration;

import com.gestionscolaire.support.BaseIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Étape 1 : rejoue la migration V56 sur un instantané de données "à l'ancienne" (cycle en texte
 * libre) dans un schéma dédié, migré jusqu'à V55 puis jusqu'à V56 - sans passer par le contexte
 * Spring, pour contrôler exactement l'état avant migration.
 */
@Tag("etape-1")
class MigrationCycleProfilTest {

    private static final String SCHEMA = "test_migration_v56";
    private static Connection connexion;

    @BeforeAll
    static void migrerAvecDonneesAnciennes() throws Exception {
        Flyway jusquA = Flyway.configure()
                .dataSource(BaseIntegrationTest.urlBase(), BaseIntegrationTest.utilisateurBase(), BaseIntegrationTest.motDePasseBase())
                .schemas(SCHEMA)
                .cleanDisabled(false)
                .target("55")
                .load();
        jusquA.clean();
        jusquA.migrate();

        connexion = DriverManager.getConnection(BaseIntegrationTest.urlBase(),
                BaseIntegrationTest.utilisateurBase(), BaseIntegrationTest.motDePasseBase());
        try (Statement st = connexion.createStatement()) {
            st.execute("SET search_path TO " + SCHEMA);
            st.execute("""
                    INSERT INTO etablissement (id, nom) VALUES
                     ('11111111-0000-0000-0000-000000000001','Ecole fondamentale X'),
                     ('11111111-0000-0000-0000-000000000002','Groupe scolaire Y'),
                     ('11111111-0000-0000-0000-000000000003','Lycée Z'),
                     ('11111111-0000-0000-0000-000000000004','Sans niveau'),
                     ('11111111-0000-0000-0000-000000000005','Mixte')""");
            st.execute("""
                    INSERT INTO niveau (libelle, ordre, cycle, etablissement_id) VALUES
                     ('1ère année',1,NULL,'11111111-0000-0000-0000-000000000001'),
                     ('7e année',7,NULL,'11111111-0000-0000-0000-000000000001'),
                     ('9ème année',9,'','11111111-0000-0000-0000-000000000001'),
                     ('Petite section',0,NULL,'11111111-0000-0000-0000-000000000001'),
                     ('CP',1,'Primaire','11111111-0000-0000-0000-000000000002'),
                     ('8e',8,'Collège','11111111-0000-0000-0000-000000000002'),
                     ('10e année',10,'Lycée','11111111-0000-0000-0000-000000000002'),
                     ('Terminale',12,NULL,'11111111-0000-0000-0000-000000000002'),
                     ('11e',11,NULL,'11111111-0000-0000-0000-000000000003'),
                     ('Tle SE',12,NULL,'11111111-0000-0000-0000-000000000003'),
                     ('Licence 1',1,NULL,'11111111-0000-0000-0000-000000000005'),
                     ('L2',2,NULL,'11111111-0000-0000-0000-000000000005'),
                     ('9e',3,NULL,'11111111-0000-0000-0000-000000000005')""");
        }

        Flyway.configure()
                .dataSource(BaseIntegrationTest.urlBase(), BaseIntegrationTest.utilisateurBase(), BaseIntegrationTest.motDePasseBase())
                .schemas(SCHEMA)
                .target("56")
                .load()
                .migrate();
    }

    @AfterAll
    static void nettoyer() throws Exception {
        if (connexion != null) {
            try (Statement st = connexion.createStatement()) {
                st.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
            }
            connexion.close();
        }
    }

    @Test
    void lesNiveauxSontClassesDApresLAncienCycleOuLeLibelle() throws Exception {
        assertThat(cycleDe("1ère année")).isEqualTo("FONDAMENTAL_1");
        assertThat(cycleDe("7e année")).isEqualTo("FONDAMENTAL_2");
        assertThat(cycleDe("9ème année")).isEqualTo("FONDAMENTAL_2");
        assertThat(cycleDe("CP")).isEqualTo("FONDAMENTAL_1");
        assertThat(cycleDe("8e")).isEqualTo("FONDAMENTAL_2");
        assertThat(cycleDe("10e année")).isEqualTo("SECONDAIRE");
        assertThat(cycleDe("Terminale")).isEqualTo("SECONDAIRE");
        assertThat(cycleDe("Tle SE")).isEqualTo("SECONDAIRE");
        assertThat(cycleDe("Licence 1")).isEqualTo("UNIVERSITE");
        // Seed V2 ("Premiere annee", ancien cycle "Superieur") : c'est l'ancien texte qui décide.
        assertThat(cycleDe("Premiere annee")).isEqualTo("UNIVERSITE");
    }

    @Test
    void leProfilEstDeduitDesNiveaux() throws Exception {
        assertThat(profilDe("Ecole fondamentale X")).isEqualTo("FONDAMENTAL");
        assertThat(profilDe("Groupe scolaire Y")).isEqualTo("FONDAMENTAL_SECONDAIRE");
        assertThat(profilDe("Lycée Z")).isEqualTo("SECONDAIRE");
        assertThat(profilDe("INTEC SUP")).isEqualTo("UNIVERSITE");
    }

    @Test
    void lesCasAmbigusSontTracesARTrancherSansBloquerLaMigration() throws Exception {
        List<String> types = lignes("SELECT type || ':' || detail FROM migration_cycle_ambiguite ORDER BY type");
        assertThat(types).anyMatch(l -> l.startsWith("NIVEAU_NON_RECONNU") && l.contains("Petite section") && l.contains("à trancher"));
        assertThat(types).anyMatch(l -> l.startsWith("ETABLISSEMENT_SANS_NIVEAU") && l.contains("Sans niveau"));
        assertThat(types).anyMatch(l -> l.startsWith("MELANGE_UNIVERSITE_ET_AUTRE") && l.contains("Mixte"));
        // Aucun niveau ni établissement reconnu n'est signalé à tort.
        assertThat(types).noneMatch(l -> l.contains("Terminale") || l.contains("Groupe scolaire Y"));
        // Même un cas non reconnu reçoit une valeur : l'application continue de démarrer.
        assertThat(lignes("SELECT count(*) FROM niveau WHERE cycle IS NULL")).containsExactly("0");
    }

    private String cycleDe(String libelle) throws Exception {
        return lignes("SELECT cycle FROM niveau WHERE libelle = '" + libelle.replace("'", "''") + "'").get(0);
    }

    private String profilDe(String nom) throws Exception {
        return lignes("SELECT profil FROM etablissement WHERE nom = '" + nom.replace("'", "''") + "'").get(0);
    }

    private List<String> lignes(String sql) throws Exception {
        List<String> resultat = new ArrayList<>();
        try (Statement st = connexion.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                resultat.add(rs.getString(1));
            }
        }
        return resultat;
    }
}
