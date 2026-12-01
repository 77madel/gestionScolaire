package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Test de bout en bout sur une vraie base PostgreSQL (Testcontainers) : Flyway
 * exécute les migrations réelles (V1 à V3), puis on vérifie le flux complet
 * login -> jeton -> accès à une route protégée -> refus sans jeton.
 *
 * Nécessite Docker en cours d'exécution sur la machine qui lance les tests
 * (`mvn test` échouera sinon avec une erreur explicite de Testcontainers).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthIntegrationTest {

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
    }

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
