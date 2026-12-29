package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Test de bout en bout sur une vraie base PostgreSQL (Testcontainers) : Flyway
 * exécute les migrations réelles (V1 à V3), puis on vérifie le flux complet
 * login -> jeton -> accès à une route protégée -> refus sans jeton.
 *
 * Base fournie par BaseIntegrationTest : Testcontainers (Docker) par défaut, ou la base désignée
 * par la variable d'environnement TEST_DB_URL sur un poste sans Docker.
 */
class AuthIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void login_devraitReussir_avecLesIdentifiantsDuJeuDeTest() throws Exception {
        LoginRequestDto requete = new LoginRequestDto("admin", "Password123!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(requete)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMINISTRATEUR"));
    }

    @Test
    void login_devraitEchouer_avecUnMauvaisMotDePasse() throws Exception {
        LoginRequestDto requete = new LoginRequestDto("admin", "mauvais-mot-de-passe");

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(requete)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void routeProtegee_devraitRefuser_sansJeton() throws Exception {
        mockMvc.perform(get("/api/eleves"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void routeProtegee_devraitAutoriser_avecJetonValide() throws Exception {
        LoginRequestDto requete = new LoginRequestDto("admin", "Password123!");

        String reponseJson = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(requete)))
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(reponseJson).get("token").asText();

        mockMvc.perform(get("/api/eleves").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    /** Le premier compte SUPER_ADMIN (V33) reste rattaché à un établissement : il doit quand même tous les suivre. */
    @Test
    void superAdministrateur_rattacheAUnEtablissement_voitLeJournalDesAutres() throws Exception {
        UUID autre = UUID.randomUUID();
        String hash = jdbc.queryForObject("SELECT mot_de_passe_hash FROM utilisateur WHERE login = 'super.admin'", String.class);
        jdbc.update("INSERT INTO etablissement (id, nom, profil) VALUES (?, 'Autre école', 'SECONDAIRE')", autre);
        jdbc.update("INSERT INTO journal_audit (id, action, entite_concernee, id_entite, ancienne_valeur, nouvelle_valeur, date_action, etablissement_id) VALUES (gen_random_uuid(), 'ESSAI', 'Note', gen_random_uuid(), '8', '14', now(), ?)", autre);
        jdbc.update("UPDATE utilisateur SET mot_de_passe_hash = (SELECT mot_de_passe_hash FROM utilisateur WHERE login = 'admin') WHERE login = 'super.admin'");
        try {
            String reponse = mockMvc.perform(post("/api/auth/login").contentType("application/json")
                    .content(objectMapper.writeValueAsString(new LoginRequestDto("super.admin", "Password123!")))).andReturn().getResponse().getContentAsString();
            String jeton = "Bearer " + objectMapper.readTree(reponse).get("token").asText();
            mockMvc.perform(get("/api/statistiques/plateforme").header("Authorization", jeton)).andExpect(status().isOk());
            mockMvc.perform(get("/api/journal-audit/plateforme?action=ESSAI").header("Authorization", jeton))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].etablissementId").value(autre.toString()))
                    .andExpect(jsonPath("$.content[0].ancienneValeur").isEmpty()).andExpect(jsonPath("$.content[0].nouvelleValeur").isEmpty());
        } finally {
            jdbc.update("UPDATE utilisateur SET mot_de_passe_hash = ? WHERE login = 'super.admin'", hash);
            jdbc.update("DELETE FROM journal_audit WHERE etablissement_id = ?", autre);
            jdbc.update("DELETE FROM etablissement WHERE id = ?", autre);
        }
    }
}
