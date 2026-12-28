package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Point resté ouvert au récapitulatif : "charge horaire max non réaffichée en modification".
 * Côté serveur, la valeur enregistrée doit être renvoyée telle quelle par la lecture suivante
 * (le formulaire Angular la réinjecte ensuite - cf. enseignant-form.component.spec.ts).
 */
@Tag("etape-0")
class ChargeHoraireEnseignantTest extends BaseIntegrationTest {

    /** Enseignant du seed V2 (établissement A). */
    private static final String ENSEIGNANT_A = "e0000000-0000-0000-0000-000000000001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void laChargeHoraireMaxEnregistreeEstRenvoyeeALaLectureSuivante() throws Exception {
        String jeton = jeton();
        String corps = """
                {"nom":"Kone","prenom":"Moussa","specialite":"Mathematiques","telephone":"0100000003",
                 "email":"m.kone@ecole.test","dateEmbauche":"2020-09-01","statut":"ACTIF",
                 "matriculeEnseignant":"ENS-2026-001","volumeHoraireMax":18}
                """;

        mockMvc.perform(put("/api/enseignants/" + ENSEIGNANT_A)
                        .header("Authorization", "Bearer " + jeton)
                        .contentType("application/json")
                        .content(corps))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/enseignants/" + ENSEIGNANT_A).header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.volumeHoraireMax").value(18));
    }

    private String jeton() throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto("admin", "Password123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(reponse).get("token").asText();
    }
}
