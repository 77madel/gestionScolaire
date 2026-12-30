package com.gestionscolaire.examens;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 5 : routes des examens nationaux. Lycée B (profil SECONDAIRE) : BAC actif, DEF absent.
 * Sa Terminale (examens-lycee-b.sql) est le dernier niveau du secondaire de B : elle présente le BAC.
 */
@Tag("etape-5")
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/examens-lycee-b.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ExamenNationalApiTest extends BaseIntegrationTest {

    private static final String ANNEE_B = "bbbb0000-0000-0000-0000-0000000a0001";
    private static final String ELEVE_B = "bbbb0000-0000-0000-0000-00000000e1e2";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unLyceeOuvreLeBacEtPasLeDef() throws Exception {
        String jeton = jeton("admin.lyceeb");
        JsonNode choix = objectMapper.readTree(mockMvc.perform(get("/api/examens/choix").param("anneeScolaireId", ANNEE_B).header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk()).andExpect(jsonPath("$.types[?(@ == 'DEF')]").isEmpty()).andExpect(jsonPath("$.types[?(@ == 'BAC')]").isNotEmpty()).andReturn().getResponse().getContentAsString());
        String terminale = null;
        for (JsonNode c : choix.get("classes")) {
            terminale = "BAC".equals(c.get("examen").asText()) ? c.get("id").asText() : terminale;
        }
        mockMvc.perform(post("/api/examens").header("Authorization", "Bearer " + jeton).contentType("application/json").content(session("DEF", terminale))).andExpect(status().isConflict());

        String session = objectMapper.readTree(mockMvc.perform(post("/api/examens").header("Authorization", "Bearer " + jeton).contentType("application/json").content(session("BAC", terminale)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode candidats = objectMapper.readTree(mockMvc.perform(get("/api/examens/" + session + "/candidats").header("Authorization", "Bearer " + jeton)).andExpect(status().isOk())
                // La 10e A n'est pas une classe d'examen : son élève n'est pas candidat.
                .andExpect(jsonPath("$.candidats[?(@.eleveId == 'bbbb0000-0000-0000-0000-00000000e1e0')]").isEmpty()).andReturn().getResponse().getContentAsString()).get("candidats");
        String candidat = null;
        for (JsonNode c : candidats) {
            candidat = ELEVE_B.equals(c.get("eleveId").asText()) ? c.get("id").asText() : candidat;
        }
        mockMvc.perform(put("/api/examens/" + session + "/resultats").header("Authorization", "Bearer " + jeton).contentType("application/json")
                .content("{\"resultats\":[{\"candidatId\":\"" + candidat + "\",\"resultat\":\"ADMIS\",\"mention\":\"Bien\"}]}")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/examens/" + session + "/candidats").header("Authorization", "Bearer " + jeton)).andExpect(jsonPath("$.candidats[?(@.eleveId == '" + ELEVE_B + "')].resultat").value("ADMIS"));
    }

    private static String session(String type, String classe) {
        return "{\"anneeScolaireId\":\"" + ANNEE_B + "\",\"type\":\"" + type + "\",\"libelle\":\"" + type + "\",\"classes\":[\"" + classe + "\"]}";
    }

    private String jeton(String login) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, "Password123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(reponse).get("token").asText();
    }
}
