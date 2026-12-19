package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 8 (S3) : parcours Licence 1 complet dans une université - offre S1/S2 de 60 crédits,
 * notes de session normale, rattrapage réservé aux UE non acquises, relevé et passage. Le module
 * reste invisible (404) pour un lycée.
 */
@Tag("etape-8")
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/universite-c.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class LmdApiTest extends BaseIntegrationTest {

    private static final String L1 = "cccc0000-0000-0000-0000-0000000b0013";
    private static final String ANNEE = "cccc0000-0000-0000-0000-0000000a0001";
    private static final String AWA = "cccc0000-0000-0000-0000-00000000e1e1";
    private static final String MOUSSA = "cccc0000-0000-0000-0000-00000000e1e2";
    private static final String GROUPE_L1 = "cccc0000-0000-0000-0000-0000000c0001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String jeton;

    @Test
    void S3_parcoursLicence1Complet() throws Exception {
        jeton = "Bearer " + jetonDe("admin.univc");

        // Offre : L1 = S1 (UE1 12 crédits, UE2 18 crédits) + S2 (UE3 30 crédits).
        String parcours = creer("/api/lmd/parcours", Map.of("domaine", "Sciences et technologies",
                "mention", "Informatique", "libelle", "Génie logiciel")).get("id").asText();
        String s1 = creer("/api/lmd/semestres", Map.of("parcoursId", parcours, "niveauId", L1, "numero", 1)).get("id").asText();
        String s2 = creer("/api/lmd/semestres", Map.of("parcoursId", parcours, "niveauId", L1, "numero", 2)).get("id").asText();
        envoyer(post("/api/lmd/semestres"), Map.of("parcoursId", parcours, "niveauId", L1, "numero", 3))
                .andExpect(status().isConflict());
        String ue1 = creer("/api/lmd/ue", Map.of("semestreId", s1, "code", "UE1", "libelle", "Algorithmique", "credits", 12)).get("id").asText();
        String ue2 = creer("/api/lmd/ue", Map.of("semestreId", s1, "code", "UE2", "libelle", "Mathématiques", "credits", 18)).get("id").asText();
        String ue3 = creer("/api/lmd/ue", Map.of("semestreId", s2, "code", "UE3", "libelle", "Programmation", "credits", 30)).get("id").asText();
        String algo = creer("/api/lmd/ecue", Map.of("ueId", ue1, "libelle", "Algorithmique 1", "coefficient", 1)).get("id").asText();
        String analyse = creer("/api/lmd/ecue", Map.of("ueId", ue2, "libelle", "Analyse", "coefficient", 2)).get("id").asText();
        String algebre = creer("/api/lmd/ecue", Map.of("ueId", ue2, "libelle", "Algèbre", "coefficient", 1)).get("id").asText();
        String java = creer("/api/lmd/ecue", Map.of("ueId", ue3, "libelle", "Java", "coefficient", 1)).get("id").asText();

        JsonNode offre = lire(get("/api/lmd/parcours/" + parcours + "/semestres"));
        assertThat(offre.findValuesAsText("code")).containsSubsequence("S1", "S2");
        assertThat(offre.get(0).get("creditsTotal").asInt() + offre.get(1).get("creditsTotal").asInt()).isEqualTo(60);

        // Session normale : Awa échoue au S1 (UE1 8 ; UE2 (9x2+9)/3 = 9), Moussa le valide.
        note(algo, AWA, "NORMALE", 8).andExpect(status().isOk());
        note(analyse, AWA, "NORMALE", 9).andExpect(status().isOk());
        note(algebre, AWA, "NORMALE", 9).andExpect(status().isOk());
        note(algo, MOUSSA, "NORMALE", 12).andExpect(status().isOk());
        note(analyse, MOUSSA, "NORMALE", 11).andExpect(status().isOk());
        note(algebre, MOUSSA, "NORMALE", 10).andExpect(status().isOk());

        JsonNode resultats = lire(get("/api/lmd/semestres/" + s1 + "/resultats").param("anneeScolaireId", ANNEE));
        JsonNode awa = ligne(resultats, AWA).get("resultat");
        assertThat(awa.get("valide").asBoolean()).isFalse();
        assertThat(awa.get("rattrapageOuvert").asBoolean()).isTrue();
        assertThat(awa.get("uesARattraper").toString()).contains("UE1");
        assertThat(ligne(resultats, MOUSSA).get("resultat").get("creditsAcquis").asInt()).isEqualTo(30);

        // Rattrapage : refusé à Moussa (semestre validé), ouvert à Awa.
        note(algo, MOUSSA, "RATTRAPAGE", 15).andExpect(status().isConflict());
        note(algo, AWA, "RATTRAPAGE", 14).andExpect(status().isOk());
        // UE1 14 (12 crédits), UE2 9 (18 crédits) : moyenne (168 + 162) / 30 = 11 => validé par compensation.
        awa = ligne(lire(get("/api/lmd/semestres/" + s1 + "/resultats").param("anneeScolaireId", ANNEE)), AWA).get("resultat");
        assertThat(awa.get("moyenne").decimalValue()).isEqualByComparingTo("11");
        assertThat(awa.get("valide").asBoolean()).isTrue();
        assertThat(awa.get("parCompensation").asBoolean()).isTrue();
        assertThat(awa.get("creditsAcquis").asInt()).isEqualTo(30);

        JsonNode releve = lire(get("/api/lmd/semestres/" + s1 + "/releve").param("anneeScolaireId", ANNEE).param("eleveId", AWA));
        assertThat(releve.get("semestre").asText()).isEqualTo("S1");
        assertThat(releve.get("matricule").asText()).isEqualTo("C-2025-00001");
        assertThat(releve.get("mention").asText()).isEqualTo("Informatique");

        // Passage : en attente tant que le S2 n'est pas noté, puis admise avec 60 crédits.
        assertThat(ligne(progression(parcours), AWA).get("decision").asText()).isEqualTo("EN_ATTENTE");
        note(java, AWA, "NORMALE", 10).andExpect(status().isOk());
        JsonNode passage = ligne(progression(parcours), AWA);
        assertThat(passage.get("decision").asText()).isEqualTo("ADMIS");
        assertThat(passage.get("creditsAcquis").asInt()).isEqualTo(60);

        // Une UE notée ne se supprime plus.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/lmd/ue/" + ue1)
                .header("Authorization", jeton)).andExpect(status().isConflict());

        // Étudiant majeur : inscription sans aucun tuteur.
        String etudiant = creer("/api/eleves", Map.of("nom", "Konate", "prenom", "Ibrahim", "dateNaissance", "2003-04-04",
                "sexe", "M")).get("id").asText();
        envoyer(post("/api/inscriptions"), Map.of("eleveId", etudiant, "classeId", GROUPE_L1, "anneeScolaireId", ANNEE,
                "type", "NOUVELLE")).andExpect(r -> assertThat(r.getResponse().getStatus()).isBetween(200, 201));
    }

    @Test
    void leModuleLmdNExistePasPourUnLycee() throws Exception {
        mockMvc.perform(get("/api/lmd/parcours").header("Authorization", "Bearer " + jetonDe("admin.lyceeb")))
                .andExpect(status().isNotFound());
    }

    private JsonNode progression(String parcours) throws Exception {
        return lire(get("/api/lmd/progression").param("parcoursId", parcours).param("niveauId", L1).param("anneeScolaireId", ANNEE));
    }

    private ResultActions note(String ecue, String eleve, String session, int valeur) throws Exception {
        return envoyer(put("/api/lmd/notes"), Map.of("ecueId", ecue, "eleveId", eleve, "anneeScolaireId", ANNEE,
                "session", session, "valeur", valeur));
    }

    private static JsonNode ligne(JsonNode lignes, String eleveId) {
        for (JsonNode l : lignes) {
            if (l.get("eleveId").asText().equals(eleveId)) {
                return l;
            }
        }
        throw new AssertionError("Aucune ligne pour " + eleveId + " dans " + lignes);
    }

    private JsonNode creer(String url, Map<String, ?> corps) throws Exception {
        String reponse = envoyer(post(url), corps)
                .andExpect(r -> assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isBetween(200, 201))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(reponse);
    }

    private ResultActions envoyer(MockHttpServletRequestBuilder requete, Map<String, ?> corps) throws Exception {
        return mockMvc.perform(requete.header("Authorization", jeton).contentType("application/json")
                .content(objectMapper.writeValueAsString(corps)));
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return objectMapper.readTree(mockMvc.perform(requete.header("Authorization", jeton))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String jetonDe(String login) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, "Password123!"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();
    }
}
