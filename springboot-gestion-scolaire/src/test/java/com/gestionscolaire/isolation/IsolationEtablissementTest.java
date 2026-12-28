package com.gestionscolaire.isolation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 0 du plan "profils d'établissement" : fige l'isolation multi-établissement sur une vraie
 * base (migrations Flyway réelles + jeu de test donnees/etablissement-b.sql), avant toute refonte.
 *
 * A = établissement du seed V2 (compte "admin"), B = "Lycée B (test)" (compte "admin.lyceeb").
 * Les identifiants de B commencent tous par "bbbb0000" : aucune réponse lue par A ne doit en contenir.
 *
 * Comportement actuel figé ici : l'accès direct à une ressource d'un autre établissement renvoie
 * 403 (SecurityService.verifierMemeEtablissement). Passer à 404 serait un changement fonctionnel,
 * à faire dans un lot dédié en mettant ce test à jour.
 */
@Tag("etape-0")
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class IsolationEtablissementTest extends BaseIntegrationTest {

    private static final String MOT_DE_PASSE_TEST = "Password123!";
    private static final String PREFIXE_IDS_B = "bbbb0000-";
    private static final String ANNEE_B = "bbbb0000-0000-0000-0000-0000000a0001";
    private static final String ANNEE_A = "a0000000-0000-0000-0000-000000000001";
    private static final String ELEVE_A = "e1ec0000-0000-0000-0000-000000000001";
    private static final String ELEVE_B = "bbbb0000-0000-0000-0000-00000000e1e0";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    static Stream<String> routesDeListe() {
        return Stream.of(
                "/api/eleves",
                "/api/niveaux",
                "/api/enseignants",
                "/api/tuteurs",
                "/api/matieres",
                "/api/salles",
                "/api/filieres",
                "/api/annees-scolaires",
                "/api/utilisateurs",
                "/api/inscriptions/classe/bbbb0000-0000-0000-0000-0000000c0001",
                // Listes paramétrées par un id parent : A passe délibérément l'année de B.
                "/api/classes?anneeScolaireId=" + ANNEE_B,
                "/api/depenses?anneeScolaireId=" + ANNEE_B);
    }

    static Stream<String> ressourcesDeB() {
        return Stream.of(
                "/api/eleves/" + ELEVE_B,
                "/api/niveaux/bbbb0000-0000-0000-0000-0000000b0010",
                "/api/classes/bbbb0000-0000-0000-0000-0000000c0001",
                "/api/enseignants/bbbb0000-0000-0000-0000-0000000e0001",
                "/api/annees-scolaires/" + ANNEE_B,
                "/api/paiements-scolarite/bbbb0000-0000-0000-0000-000000002001",
                "/api/inscriptions/eleve/" + ELEVE_B + "/historique",
                "/api/export/enseignants/bbbb0000-0000-0000-0000-0000000e0001/fiche-charge/pdf",
                "/api/export/edt/classe/bbbb0000-0000-0000-0000-0000000c0001/pdf?anneeScolaireId=" + ANNEE_B,
                "/api/paiements-scolarite?eleveId=" + ELEVE_B + "&anneeScolaireId=" + ANNEE_B);
    }

    @ParameterizedTest
    @MethodSource("routesDeListe")
    void uneListeLueParANeContientJamaisDeDonneeDeB(String route) throws Exception {
        String corps = mockMvc.perform(get(route).header("Authorization", "Bearer " + jeton("admin")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(corps).doesNotContain(PREFIXE_IDS_B);
    }

    @ParameterizedTest
    @MethodSource("ressourcesDeB")
    void lAccesDirectParIdAUneRessourceDeBEstRefuse(String route) throws Exception {
        mockMvc.perform(get(route).header("Authorization", "Bearer " + jeton("admin")))
                .andExpect(status().isForbidden());
    }

    /** Sens inverse, et contrôle que le test n'est pas vert "par vide" : B voit bien ses propres données. */
    @Test
    void bVoitSesDonneesMaisPasCellesDeA() throws Exception {
        String jetonB = jeton("admin.lyceeb");

        String eleves = mockMvc.perform(get("/api/eleves").header("Authorization", "Bearer " + jetonB))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(eleves).contains(ELEVE_B).doesNotContain(ELEVE_A);

        mockMvc.perform(get("/api/eleves/" + ELEVE_A).header("Authorization", "Bearer " + jetonB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/annees-scolaires/" + ANNEE_A).header("Authorization", "Bearer " + jetonB))
                .andExpect(status().isForbidden());
    }

    @Test
    void aVoitBienSesPropresEleves() throws Exception {
        mockMvc.perform(get("/api/eleves/" + ELEVE_A).header("Authorization", "Bearer " + jeton("admin")))
                .andExpect(status().isOk());
    }

    private String jeton(String login) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, MOT_DE_PASSE_TEST))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(reponse);
        return json.get("token").asText();
    }
}
