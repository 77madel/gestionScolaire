package com.gestionscolaire.securite;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 7 : le délai de déconnexion après inactivité se règle par établissement (3 minutes par
 * défaut, de 1 à 240) et l'interface le lit dans /api/etablissement/profil.
 */
@Tag("etape-7")
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class DelaiInactiviteTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void leDelaiSeRegleSeLitDansLeProfilEtResteSiLeClientNeLEnvoiePas() throws Exception {
        // Une seule connexion : une nouvelle connexion invalide les jetons précédents du compte.
        String jeton = "Bearer " + objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto("admin.lyceeb", "Password123!"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();

        ObjectNode configuration = (ObjectNode) lire(mockMvc.perform(get("/api/etablissement").header("Authorization", jeton)));
        assertThat(configuration.get("delaiInactiviteMinutes").asInt()).isEqualTo(15);
        assertThat(lire(mockMvc.perform(get("/api/etablissement/profil").header("Authorization", jeton)))
                .get("delaiInactiviteMinutes").asInt()).isEqualTo(15);
        String id = configuration.get("id").asText();

        try {
            configuration.put("delaiInactiviteMinutes", 30);
            enregistrer(id, configuration, jeton).andExpect(status().isOk());
            assertThat(delaiDuProfil(jeton)).isEqualTo(30);

            configuration.put("delaiInactiviteMinutes", 0);
            enregistrer(id, configuration, jeton).andExpect(status().isBadRequest());
            configuration.put("delaiInactiviteMinutes", 241);
            enregistrer(id, configuration, jeton).andExpect(status().isBadRequest());
            assertThat(delaiDuProfil(jeton)).isEqualTo(30);

            // Un ancien écran qui n'envoie pas le champ ne remet pas le délai à sa valeur par défaut.
            configuration.remove("delaiInactiviteMinutes");
            enregistrer(id, configuration, jeton).andExpect(status().isOk());
            assertThat(delaiDuProfil(jeton)).isEqualTo(30);
        } finally {
            configuration.put("delaiInactiviteMinutes", 15);
            enregistrer(id, configuration, jeton).andExpect(status().isOk());
        }
    }

    private org.springframework.test.web.servlet.ResultActions enregistrer(String id, JsonNode corps, String jeton) throws Exception {
        return mockMvc.perform(put("/api/etablissement/" + id).header("Authorization", jeton)
                .contentType("application/json").content(objectMapper.writeValueAsString(corps)));
    }

    private int delaiDuProfil(String jeton) throws Exception {
        return lire(mockMvc.perform(get("/api/etablissement/profil").header("Authorization", jeton)))
                .get("delaiInactiviteMinutes").asInt();
    }

    private JsonNode lire(org.springframework.test.web.servlet.ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
}
