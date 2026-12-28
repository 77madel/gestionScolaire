package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Le reçu PDF se télécharge de bout en bout (vraie base, open-in-view=false) : avant, l'élève et
 * l'année du paiement, chargés en LAZY, n'étaient plus accessibles une fois la transaction du
 * service terminée, et tout téléchargement échouait ("Téléchargement impossible").
 */
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
// Comme en production (application.yml principal) : le application.yml de test ne le fixe pas.
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class RecuPaiementIntegrationTest extends BaseIntegrationTest {

    private static final String PAIEMENT_B = "bbbb0000-0000-0000-0000-000000002001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void leRecuSeTelecharge_avecLElevLeMontantEtLeResteAPayer() throws Exception {
        byte[] pdf = mockMvc.perform(get("/api/paiements-scolarite/" + PAIEMENT_B + "/recu/pdf")
                        .header("Authorization", "Bearer " + jeton("admin.lyceeb")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        String texte;
        try (PDDocument document = PDDocument.load(pdf)) {
            texte = new PDFTextStripper().getText(document);
        }
        assertThat(texte).contains("Oumou Keita").contains("2025-2026").contains("25 000 FCFA")
                .contains("Situation de paiement");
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
