package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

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
}
