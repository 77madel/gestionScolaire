package com.gestionscolaire.examens;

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
    void moduleDefAbsentDansUnLycee() throws Exception {
        mockMvc.perform(get("/api/examens/def/candidats").param("anneeScolaireId", ANNEE_B)
                        .header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isNotFound());
    }

    @Test
    void moduleBacAbsentDansUneUniversite() throws Exception {
        mockMvc.perform(get("/api/examens/bac/candidats").param("anneeScolaireId", ANNEE_B)
                        .header("Authorization", "Bearer " + jeton("admin")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unLyceeSaisitLeResultatDuBacDeSesCandidats() throws Exception {
        String jeton = jeton("admin.lyceeb");
        mockMvc.perform(put("/api/examens/bac/resultats").header("Authorization", "Bearer " + jeton)
                        .contentType("application/json")
                        .content("{\"eleveId\":\"" + ELEVE_B + "\",\"anneeScolaireId\":\"" + ANNEE_B + "\",\"resultat\":\"ADMIS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultat").value("ADMIS"));
        mockMvc.perform(get("/api/examens/bac/candidats").param("anneeScolaireId", ANNEE_B)
                        .header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eleveId == '" + ELEVE_B + "')].resultat").value("ADMIS"))
                // La 10e A n'est pas une classe d'examen : son élève n'est pas candidat.
                .andExpect(jsonPath("$[?(@.eleveId == 'bbbb0000-0000-0000-0000-00000000e1e0')]").isEmpty());
        mockMvc.perform(put("/api/examens/bac/resultats").header("Authorization", "Bearer " + jeton)
                        .contentType("application/json")
                        .content("{\"eleveId\":\"bbbb0000-0000-0000-0000-00000000e1e0\",\"anneeScolaireId\":\"" + ANNEE_B
                                + "\",\"resultat\":\"ADMIS\"}"))
                .andExpect(status().isConflict());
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
