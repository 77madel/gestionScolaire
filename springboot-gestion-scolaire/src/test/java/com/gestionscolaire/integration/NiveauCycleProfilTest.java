package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 1 : cycle porté par le niveau, profil choisi à la création et verrouillé dès la première
 * inscription. B = "Lycée B (test)" (profil SECONDAIRE, une inscription), cf. donnees/etablissement-b.sql.
 */
@Tag("etape-1")
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class NiveauCycleProfilTest extends BaseIntegrationTest {

    private static final String ETABLISSEMENT_B = "bbbb0000-0000-0000-0000-00000000e7ab";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void leProfilEtSesCyclesSontExposesALEtablissement() throws Exception {
        mockMvc.perform(get("/api/etablissement/profil").header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profil").value("SECONDAIRE"))
                .andExpect(jsonPath("$.cyclesAutorises", containsInAnyOrder("SECONDAIRE")));
    }

    @Test
    void unNiveauUniversitaireEstRefuseDansUnLycee() throws Exception {
        mockMvc.perform(post("/api/niveaux").header("Authorization", "Bearer " + jeton("admin.lyceeb"))
                        .contentType("application/json")
                        .content("{\"libelle\":\"Licence 1\",\"ordre\":40,\"cycle\":\"UNIVERSITE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("n'appartient pas au profil de l'établissement")));
    }

    @Test
    void unNiveauDuBonCycleEstAccepte() throws Exception {
        // Libellé et ordre uniques : le test reste rejouable sur une base déjà utilisée (TEST_DB_URL).
        int ordre = 100 + (int) (System.nanoTime() % 100_000);
        mockMvc.perform(post("/api/niveaux").header("Authorization", "Bearer " + jeton("admin.lyceeb"))
                        .contentType("application/json")
                        .content("{\"libelle\":\"11e année " + ordre + "\",\"ordre\":" + ordre + ",\"cycle\":\"SECONDAIRE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cycle").value("SECONDAIRE"));
    }

    @Test
    void unNiveauSansCycleEstRefuse() throws Exception {
        mockMvc.perform(post("/api/niveaux").header("Authorization", "Bearer " + jeton("admin.lyceeb"))
                        .contentType("application/json")
                        .content("{\"libelle\":\"Terminale\",\"ordre\":12}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void leProfilEstVerrouilleDesQuUneInscriptionExiste() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + ETABLISSEMENT_B + "/profil")
                        .header("Authorization", "Bearer " + jeton("super.admin"))
                        .contentType("application/json")
                        .content("{\"profil\":\"FONDAMENTAL_SECONDAIRE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("ne peut plus être modifié")));
    }

    @Test
    void seulLaPlateformePeutChangerLeProfil() throws Exception {
        mockMvc.perform(put("/api/etablissement/" + ETABLISSEMENT_B + "/profil")
                        .header("Authorization", "Bearer " + jeton("admin.lyceeb"))
                        .contentType("application/json")
                        .content("{\"profil\":\"FONDAMENTAL_SECONDAIRE\"}"))
                .andExpect(status().isForbidden());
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
