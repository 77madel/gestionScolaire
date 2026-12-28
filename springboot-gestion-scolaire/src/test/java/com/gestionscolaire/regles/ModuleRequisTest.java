package com.gestionscolaire.regles;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 2 : une route qui déclare un module répond 404 quand le profil de l'établissement ne
 * l'active pas. A = établissement du seed (profil UNIVERSITE depuis V56), B = "Lycée B (test)"
 * (profil SECONDAIRE). Les routes du module LMD et des examens n'existent pas encore : un
 * contrôleur de test les simule.
 */
@Tag("etape-2")
@Import(ModuleRequisTest.ControleurDeTest.class)
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ModuleRequisTest extends BaseIntegrationTest {

    @RestController
    @RequestMapping("/api/test-modules")
    static class ControleurDeTest {
        @ModuleRequis(Module.LMD)
        @GetMapping("/lmd")
        public String lmd() {
            return "ok";
        }

        @ModuleRequis(Module.EXAMEN_BAC)
        @GetMapping("/bac")
        public String bac() {
            return "ok";
        }

        @GetMapping("/sans-module")
        public String sansModule() {
            return "ok";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void routeLmdInaccessibleDansUnLycee() throws Exception {
        mockMvc.perform(get("/api/test-modules/lmd").header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isNotFound());
    }

    @Test
    void routeBacAccessibleDansUnLycee() throws Exception {
        mockMvc.perform(get("/api/test-modules/bac").header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isOk());
    }

    @Test
    void routeBacInaccessibleDansUneUniversiteEtLmdAccessible() throws Exception {
        String jeton = jeton("admin");
        mockMvc.perform(get("/api/test-modules/bac").header("Authorization", "Bearer " + jeton))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/test-modules/lmd").header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk());
    }

    @Test
    void uneRouteSansModuleResteOuverte() throws Exception {
        mockMvc.perform(get("/api/test-modules/sans-module").header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isOk());
    }

    @Test
    void leProfilExposeModulesEtLibelles() throws Exception {
        mockMvc.perform(get("/api/etablissement/profil").header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modulesActifs", hasItem("EXAMEN_BAC")))
                .andExpect(jsonPath("$.modulesActifs", not(hasItem("LMD"))))
                .andExpect(jsonPath("$.libelles.eleve").value("élève"));
        mockMvc.perform(get("/api/etablissement/profil").header("Authorization", "Bearer " + jeton("admin")))
                .andExpect(jsonPath("$.libelles.eleve").value("étudiant"));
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
