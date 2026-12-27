package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.universite.service.OutilsSecurite;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Double authentification, sessions, comptes et journal d'une université (EF-SEC-01 à 09). */
@Tag("universite")
class SecuriteApiTest extends UniversiteTestBase {

    private static final String SECURITE = API + "/securite";
    private static final String MOT_DE_PASSE = "Password123!";
    private static final String AUJOURD_HUI = "?du=" + LocalDate.now() + "&au=" + LocalDate.now();

    @BeforeEach
    @AfterEach
    void sansReglage() {
        jdbc.update("DELETE FROM univ_double_authentification");
        jdbc.update("DELETE FROM univ_reglage_securite");
        jdbc.update("DELETE FROM journal_audit WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("UPDATE utilisateur SET statut_actif = true, tentatives_echouees_connexion = 0, verrouille_jusqua = NULL WHERE etablissement_id = ?", UNIVERSITE);
    }

    // --- Double authentification (EF-SEC-04) ---

    @Test
    void unRoleSensibleRelieSonTelephonePuisSaisitUnCode() throws Exception {
        activer(List.of("SECRETARIAT"), false);
        JsonNode etape = etape(connecter("scol.univc", null));
        assertThat(etape.get("etape").asText()).isEqualTo("ENROLEMENT");
        assertThat(etape.get("qr").asText()).startsWith("iVBOR");
        assertThat(actions()).as("la session n'est pas ouverte").doesNotContain("CONNEXION_REUSSIE");
        String cle = etape.get("cle").asText();
        List<String> secours = textes(etape.get("codesSecours"));
        assertThat(secours).hasSize(8);
        assertThat(jdbc.queryForObject("SELECT cle || codes_secours FROM univ_double_authentification", String.class)).doesNotContain(cle).doesNotContain(secours.get(0));

        // Un code de secours n'active rien ; un code faux ne redonne pas la clé.
        JsonNode refus = etape(connecter("scol.univc", secours.get(0)));
        assertThat(refus.get("etape").asText()).isEqualTo("ENROLEMENT");
        assertThat(refus.get("cle").isNull()).isTrue();
        connecter("scol.univc", OutilsSecurite.code(cle, 0)).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());

        // Le même code ne ressert pas ; le suivant ouvre la session.
        assertThat(etape(connecter("scol.univc", OutilsSecurite.code(cle, 0))).get("etape").asText()).isEqualTo("CODE");
        assertThat(etape(connecter("scol.univc", null)).get("qr").isNull()).isTrue();
        connecter("scol.univc", OutilsSecurite.code(cle, 1)).andExpect(status().isOk());

        // Sans téléphone : un code de secours, une seule fois.
        connecter("scol.univc", secours.get(1).toLowerCase()).andExpect(status().isOk());
        connecter("scol.univc", secours.get(1)).andExpect(status().isPreconditionRequired());
        JsonNode compte = lire(direction, get(SECURITE)).at("/comptes/0");
        assertThat(compte.get("login").asText()).isEqualTo("scol.univc");
        assertThat(compte.get("codesSecours").asInt()).isEqualTo(7);

        // Téléphone perdu : la direction remet à zéro, et l'enrôlement recommence.
        String id = compte.get("id").asText();
        appeler(scolarite, delete(SECURITE + "/doubles/" + id), null).andExpect(status().isUnauthorized());
        appeler(direction, delete(SECURITE + "/doubles/" + id), null).andExpect(status().isOk());
        assertThat(etape(connecter("scol.univc", null)).get("cle").asText()).isNotEqualTo(cle);
    }

    @Test
    void lesCodesFauxBloquentLaConnexion() throws Exception {
        activer(List.of("SECRETARIAT"), false);
        String cle = etape(connecter("scol.univc", null)).get("cle").asText();
        connecter("scol.univc", OutilsSecurite.code(cle, 0)).andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            connecter("scol.univc", "AAAA-BBBB-CCCC").andExpect(status().isPreconditionRequired());
        }
        assertThat(etape(connecter("scol.univc", OutilsSecurite.code(cle, 1))).get("message").asText()).contains("Trop de codes faux");
        assertThat(actions()).contains("DOUBLE_AUTHENTIFICATION_BLOQUEE", "DOUBLE_AUTHENTIFICATION_ACTIVEE");
    }

    @Test
    void lesMembresDUnJuryYSontSoumis() throws Exception {
        connecter("resp.univc", null).andExpect(status().isOk());
        activer(List.of(), true);
        connecter("resp.univc", null).andExpect(status().isOk());
        UUID formation = UUID.fromString(formation("LINFO", 2));
        LocalDate debut = LocalDate.now().minusDays(30);
        UUID annee = UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1), "dateDebut", debut.toString(),
                "dateFin", debut.plusDays(200).toString())).at("/annee/id").asText());
        UUID jury = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) VALUES (?, ?, ?, ?, 1, 1, 'OUVERT', ?)",
                jury, UNIVERSITE, annee, formation, compte("admin.univc"));
        jdbc.update("INSERT INTO univ_jury_membre (etablissement_id, jury_id, utilisateur_id) VALUES (?, ?, ?)", UNIVERSITE, jury, compte("resp.univc"));
        connecter("resp.univc", null).andExpect(status().isPreconditionRequired());
        connecter("admin.univc", null).andExpect(status().isPreconditionRequired());
        connecter("scol.univc", null).andExpect(status().isOk());
    }

    @Test
    void uneSessionDejaOuverteNeSeProlongePasSansTelephone() throws Exception {
        String prolongation = objectMapper.readTree(connecter("scol.univc", null).andReturn().getResponse().getContentAsByteArray()).get("refreshToken").asText();
        activer(List.of("SECRETARIAT"), false);
        appeler(null, post("/api/auth/refresh"), Map.of("refreshToken", prolongation)).andExpect(status().isConflict());
        activer(List.of(), false);
        appeler(null, post("/api/auth/refresh"), Map.of("refreshToken", prolongation)).andExpect(status().isOk());
    }

    @Test
    void seuleLaDirectionRegleLaSecurite() throws Exception {
        for (String jeton : List.of(responsable, scolarite)) {
            appeler(jeton, get(SECURITE), null).andExpect(status().isForbidden());
            appeler(jeton, get(SECURITE + "/journal" + AUJOURD_HUI), null).andExpect(status().isForbidden());
            appeler(jeton, put(SECURITE + "/reglage"), Map.of("roles", List.of(), "jurys", false)).andExpect(status().isForbidden());
        }
        appeler(direction, put(SECURITE + "/reglage"), Map.of("roles", List.of("ELEVE"), "jurys", false)).andExpect(status().isConflict());
        // Une école n'a pas ces écrans, et sa connexion ne change pas.
        String ecole = jetonDe("admin.lyceeb");
        appeler(ecole, get(SECURITE), null).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_session s JOIN utilisateur u ON u.id = s.utilisateur_id WHERE u.login = 'admin.lyceeb'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_audit j JOIN utilisateur u ON u.id = j.utilisateur_id WHERE u.login = 'admin.lyceeb' AND j.adresse IS NOT NULL", Integer.class)).isZero();
    }

    // --- Sessions (EF-SEC-08) ---

    @Test
    void uneSessionFermeeEstRefuseeALaRequeteSuivante() throws Exception {
        appeler(scolarite, get("/api/mon-compte"), null).andExpect(status().isOk());
        JsonNode sessions = lire(direction, get(SECURITE + "/sessions"));
        JsonNode sienne = trouver(sessions, "scol.univc");
        assertThat(sienne.get("adresse").asText()).isEqualTo("127.0.0.1");
        assertThat(trouver(sessions, "admin.univc").get("moi").asBoolean()).isTrue();

        appeler(direction, delete(SECURITE + "/sessions/" + sienne.get("utilisateurId").asText()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.login == 'scol.univc')]").isEmpty());
        appeler(scolarite, get("/api/mon-compte"), null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.erreur").value("Session fermée"));
        appeler(direction, delete(SECURITE + "/sessions/" + compte("admin.univc")), null).andExpect(status().isConflict());
        UUID ailleurs = jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = 'admin.lyceeb'", UUID.class);
        appeler(direction, delete(SECURITE + "/sessions/" + ailleurs), null).andExpect(status().is4xxClientError());
        connecter("scol.univc", null).andExpect(status().isOk());
    }

    // --- Comptes (EF-SEC-01, PR-24) ---

    @Test
    void ilResteToujoursUnAdministrateur() throws Exception {
        UUID moi = compte("admin.univc");
        appeler(direction, post("/api/utilisateurs/" + moi + "/desactiver"), null).andExpect(status().isConflict());
        appeler(direction, delete("/api/utilisateurs/" + moi), null).andExpect(status().isConflict());
        JsonNode profil = lire(direction, get("/api/utilisateurs/" + moi));
        Map<String, Object> dto = objectMapper.convertValue(profil, new com.fasterxml.jackson.core.type.TypeReference<>() { });
        dto.put("role", "SECRETARIAT");
        appeler(direction, put("/api/utilisateurs/" + moi), dto).andExpect(status().isConflict());
        dto.put("role", "ADMINISTRATEUR");
        appeler(direction, put("/api/utilisateurs/" + moi), dto).andExpect(status().isOk());
        appeler(direction, post("/api/utilisateurs/" + compte("resp.univc") + "/desactiver"), null).andExpect(status().isNoContent());
    }

    @Test
    void lePersonnelAUnMotDePasseDeDouzeCaracteres() throws Exception {
        String adresse = "/api/utilisateurs/" + compte("resp.univc") + "/mot-de-passe";
        appeler(direction, post(adresse), Map.of("nouveauMotDePasse", "Court123!")).andExpect(status().isConflict());
        appeler(direction, post(adresse), Map.of("nouveauMotDePasse", MOT_DE_PASSE)).andExpect(status().isNoContent());
    }

    // --- Journal (EF-SEC-06, 07) ---

    @Test
    void leJournalGardeLAdresseEtNeSeModifiePas() throws Exception {
        activer(List.of("SECRETARIAT"), false);
        appeler(responsable, get(SECURITE), null).andExpect(status().isForbidden());
        appeler(responsable, get(SECURITE), null).andExpect(status().isForbidden());

        JsonNode journal = lire(direction, get(SECURITE + "/journal" + AUJOURD_HUI + "&action=REGLAGE_SECURITE"));
        assertThat(journal.get("total").asInt()).isEqualTo(1);
        JsonNode ligne = journal.at("/lignes/0");
        assertThat(ligne.get("login").asText()).isEqualTo("admin.univc");
        assertThat(ligne.get("adresse").asText()).isEqualTo("127.0.0.1");
        assertThat(ligne.get("avant").asText()).contains("aucun rôle");
        assertThat(ligne.get("apres").asText()).contains("SECRETARIAT");
        // Un refus répété ne remplit pas le journal.
        assertThat(lire(direction, get(SECURITE + "/journal" + AUJOURD_HUI + "&action=ACCES_REFUSE")).get("total").asInt()).isEqualTo(1);
        assertThat(lire(direction, get(SECURITE + "/journal" + AUJOURD_HUI + "&recherche=resp.univ")).get("total").asInt()).isEqualTo(1);
        assertThat(lire(direction, get(SECURITE + "/journal?du=2020-01-01&au=2020-01-02")).get("total").asInt()).isZero();
        assertThat(textes(lire(direction, get(SECURITE + "/journal/actions")))).contains("ACCES_REFUSE", "REGLAGE_SECURITE");

        assertThatThrownBy(() -> jdbc.update("UPDATE journal_audit SET nouvelle_valeur = 'x' WHERE etablissement_id = ?", UNIVERSITE))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ne se modifie pas");
        byte[] classeur = appeler(direction, get(SECURITE + "/journal/export" + AUJOURD_HUI), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook x = new XSSFWorkbook(new ByteArrayInputStream(classeur))) {
            assertThat(x.getSheetAt(0).getLastRowNum()).isGreaterThanOrEqualTo(2);
        }
        assertThat(actions()).contains("EXPORT_JOURNAL");
    }

    @Test
    void laDirectionVoitLaDerniereSauvegarde() throws Exception {
        jdbc.update("DELETE FROM execution_sauvegarde");
        jdbc.update("INSERT INTO execution_sauvegarde (type, debut, fin, reussie, message) VALUES ('SAUVEGARDE', LOCALTIMESTAMP - interval '3 days', LOCALTIMESTAMP - interval '3 days', true, 'ok')");
        JsonNode ancienne = lire(direction, get(SECURITE));
        assertThat(ancienne.at("/sauvegarde/reussie").asBoolean()).isTrue();
        assertThat(ancienne.get("sauvegardeEnRetard").asBoolean()).isTrue();
        assertThat(ancienne.at("/essaiRestauration/date").isNull()).isTrue();
        jdbc.update("INSERT INTO execution_sauvegarde (type, debut, fin, reussie, message) VALUES ('SAUVEGARDE', LOCALTIMESTAMP, LOCALTIMESTAMP, false, 'panne interne')");
        JsonNode recente = lire(direction, get(SECURITE));
        assertThat(recente.at("/sauvegarde/reussie").asBoolean()).isFalse();
        assertThat(recente.toString()).doesNotContain("panne interne");
        appeler(direction, post("/api/sauvegardes/2026-01-01_000000/tester"), null).andExpect(status().isForbidden());
        jdbc.update("DELETE FROM execution_sauvegarde");
    }

    // --- Aides ---

    private void activer(List<String> roles, boolean jurys) throws Exception {
        appeler(direction, put(SECURITE + "/reglage"), Map.of("roles", roles, "jurys", jurys)).andExpect(status().isOk());
    }

    private ResultActions connecter(String login, String code) throws Exception {
        return appeler(null, post("/api/auth/login"), new LoginRequestDto(login, MOT_DE_PASSE, code));
    }

    private JsonNode etape(ResultActions reponse) throws Exception {
        return objectMapper.readTree(reponse.andExpect(status().isPreconditionRequired()).andReturn().getResponse().getContentAsByteArray());
    }

    private List<String> actions() {
        return jdbc.queryForList("SELECT action FROM journal_audit WHERE etablissement_id = ?", String.class, UNIVERSITE);
    }

    private UUID compte(String login) {
        return jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", UUID.class, login);
    }

    private static List<String> textes(JsonNode liste) {
        List<String> textes = new java.util.ArrayList<>();
        liste.forEach(t -> textes.add(t.asText()));
        return textes;
    }

    private static JsonNode trouver(JsonNode liste, String login) {
        for (JsonNode n : liste) {
            if (n.get("login").asText().equals(login)) {
                return n;
            }
        }
        throw new AssertionError("Absent : " + login);
    }
}
