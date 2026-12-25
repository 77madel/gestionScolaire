package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Espace université, lot 1 : structure, maquettes, droits et étanchéité avec les écoles. */
@Tag("universite")
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/universite-c.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class UniversiteApiTest extends BaseIntegrationTest {

    private static final String API = "/api/universite";
    private static final UUID UNIVERSITE = UUID.fromString("cccc0000-0000-0000-0000-00000000e7ab");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbc;

    private String direction;
    private String responsable;
    private String scolarite;

    @BeforeEach
    void preparer() throws Exception {
        for (String table : new String[]{"univ_ec", "univ_ue", "univ_maquette", "univ_formation"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("DELETE FROM univ_unite WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM univ_unite");
        direction = jetonDe("admin.univc");
        responsable = jetonDe("resp.univc");
        scolarite = jetonDe("scol.univc");
    }

    @Test
    void uneEcoleNaPasAccesALEspaceUniversite() throws Exception {
        String ecole = jetonDe("admin.lyceeb");
        for (String chemin : new String[]{"/tableau-de-bord", "/unites", "/formations", "/maquettes"}) {
            appeler(ecole, get(API + chemin), null).andExpect(status().isNotFound());
        }
    }

    @Test
    void leTableauDeBordSuitLaStructureEtLesMaquettes() throws Exception {
        String formation = formation("LINFO", 1);
        JsonNode bord = lire(direction, get(API + "/tableau-de-bord"));
        assertThat(bord.get("universite").asText()).isEqualTo("Université C (test)");
        assertThat(bord.get("facultes").asInt()).isEqualTo(1);
        assertThat(bord.get("departements").asInt()).isEqualTo(1);
        assertThat(bord.get("formationsSansMaquetteValidee")).hasSize(1);

        String maquette = maquetteConforme(formation, "A");
        appeler(responsable, post(API + "/maquettes/" + maquette + "/soumettre"), null).andExpect(status().isOk());
        assertThat(lire(direction, get(API + "/tableau-de-bord")).get("maquettesAValider")).hasSize(1);
        appeler(direction, post(API + "/maquettes/" + maquette + "/valider"), null).andExpect(status().isOk());
        bord = lire(direction, get(API + "/tableau-de-bord"));
        assertThat(bord.get("maquettesValidees").asInt()).isEqualTo(1);
        assertThat(bord.get("formationsSansMaquetteValidee")).isEmpty();
    }

    @Test
    void laStructureRefuseLesDoublonsEtArchiveAuLieuDeSupprimer() throws Exception {
        String formation = formation("LINFO", 6);
        JsonNode unites = lire(scolarite, get(API + "/unites"));
        String faculte = unites.findParents("code").stream().filter(u -> u.get("type").asText().equals("FACULTE"))
                .findFirst().orElseThrow().get("id").asText();

        appeler(scolarite, post(API + "/unites"), Map.of("type", "INSTITUT", "code", "fst", "intitule", "Autre"))
                .andExpect(status().isConflict());
        appeler(scolarite, post(API + "/unites"), Map.of("type", "DEPARTEMENT", "code", "SEUL", "intitule", "Sans faculté"))
                .andExpect(status().isConflict());
        appeler(scolarite, delete(API + "/unites/" + faculte), null).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/unites/" + faculte + "/archiver"), null).andExpect(status().isConflict());

        creer(responsable, "/maquettes", Map.of("formationId", formation, "promotion", "2026-2027"));
        appeler(scolarite, delete(API + "/formations/" + formation), null).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/formations/" + formation + "/archiver"), null).andExpect(status().isOk());
        appeler(responsable, post(API + "/maquettes"), Map.of("formationId", formation, "promotion", "2027-2028"))
                .andExpect(status().isConflict());
    }

    @Test
    void uneMaquetteNonConformeNeSePubliePas() throws Exception {
        String id = creer(responsable, "/maquettes",
                Map.of("formationId", formation("LINFO", 1), "promotion", "2026-2027")).get("id").asText();
        JsonNode maquette = creer(responsable, "/maquettes/" + id + "/ue", ue("UE1", 20, "FONDAMENTALE", null));
        assertThat(maquette.get("anomalies").toString()).contains("20 crédits au lieu de 30").contains("au moins un EC");
        appeler(responsable, post(API + "/maquettes/" + id + "/soumettre"), null).andExpect(status().isConflict());

        // Les valeurs hors bornes sont refusées (PR-13).
        appeler(responsable, put(API + "/maquettes/" + id + "/regles"), regles(25, 40, 60)).andExpect(status().isBadRequest());
        appeler(responsable, put(API + "/maquettes/" + id + "/regles"), regles(10, 40, 50)).andExpect(status().isConflict());
        appeler(responsable, put(API + "/maquettes/" + id + "/regles"), regles(12, 30, 70)).andExpect(status().isOk());
        appeler(responsable, post(API + "/maquettes/" + id + "/ue"), ue("UE0", 0, "FONDAMENTALE", null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uneSeuleUeCompteParGroupeDOptions() throws Exception {
        String id = creer(responsable, "/maquettes",
                Map.of("formationId", formation("LINFO", 1), "promotion", "2026-2027")).get("id").asText();
        creer(responsable, "/maquettes/" + id + "/ue", ue("UE1", 24, "FONDAMENTALE", null));
        creer(responsable, "/maquettes/" + id + "/ue", ue("OPT1", 6, "OPTIONNELLE", "Langue"));
        JsonNode maquette = creer(responsable, "/maquettes/" + id + "/ue", ue("OPT2", 6, "OPTIONNELLE", "Langue"));
        assertThat(maquette.get("semestres").get(0).get("credits").asInt()).isEqualTo(30);
        for (int i = 1; i <= 2; i++) {
            maquette = creer(responsable, "/maquettes/ue/" + maquette.at("/semestres/0/ues/" + (i - 1) + "/ue/id").asText() + "/ec",
                    Map.of("code", "EC" + i, "intitule", "Langue", "coefficient", 1,
                            "heuresCm", 20, "heuresTd", 0, "heuresTp", 0, "heuresTpe", 0));
        }
        assertThat(maquette.at("/semestres/0/heuresTotal").asInt()).isEqualTo(20);
        appeler(responsable, post(API + "/maquettes/" + id + "/ue"), ue("OPT3", 6, "OPTIONNELLE", null))
                .andExpect(status().isConflict());
    }

    @Test
    void uneMaquetteValideeEstVerrouilleeEtSaCopieIndependante() throws Exception {
        String formation = formation("LINFO", 1);
        String id = maquetteConforme(formation, "A");
        String ue = lire(responsable, get(API + "/maquettes/" + id)).at("/semestres/0/ues/0/ue/id").asText();

        appeler(direction, post(API + "/maquettes/" + id + "/valider"), null).andExpect(status().isConflict());
        appeler(responsable, post(API + "/maquettes/" + id + "/soumettre"), null).andExpect(status().isOk());
        appeler(responsable, put(API + "/maquettes/ue/" + ue), ue("UE9", 30, "FONDAMENTALE", null)).andExpect(status().isConflict());
        JsonNode validee = lire(direction, post(API + "/maquettes/" + id + "/valider"));
        assertThat(validee.get("soumisePar").asText()).isEqualTo("Oumar Keita");
        assertThat(validee.get("valideePar").asText()).isEqualTo("Aminata Traore");
        appeler(responsable, put(API + "/maquettes/ue/" + ue), ue("UE9", 30, "FONDAMENTALE", null)).andExpect(status().isConflict());
        appeler(responsable, delete(API + "/maquettes/" + id), null).andExpect(status().isConflict());

        JsonNode copie = creer(responsable, "/maquettes/" + id + "/dupliquer", Map.of("promotion", "2027-2028"));
        assertThat(copie.get("version").asInt()).isEqualTo(2);
        assertThat(copie.get("anomalies")).isEmpty();
        appeler(responsable, put(API + "/maquettes/ue/" + copie.at("/semestres/0/ues/0/ue/id").asText()),
                ue("UENEW", 28, "FONDAMENTALE", null)).andExpect(status().isOk());
        assertThat(lire(responsable, get(API + "/maquettes/" + id)).at("/semestres/0/credits").asInt()).isEqualTo(30);
        appeler(responsable, delete(API + "/maquettes/" + copie.get("id").asText()), null).andExpect(status().isNoContent());
    }

    @Test
    void celuiQuiSoumetNeValidePasEtLaDirectionPeutRenvoyer() throws Exception {
        String id = maquetteConforme(formation("LINFO", 1), "A");
        appeler(direction, post(API + "/maquettes/" + id + "/soumettre"), null).andExpect(status().isOk());
        appeler(direction, post(API + "/maquettes/" + id + "/valider"), null).andExpect(status().isConflict());
        JsonNode renvoyee = objectMapper.readTree(appeler(direction, post(API + "/maquettes/" + id + "/retourner"),
                Map.of("motif", "Volumes à revoir")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(renvoyee.get("statut").asText()).isEqualTo("BROUILLON");
        assertThat(renvoyee.get("motifRetour").asText()).isEqualTo("Volumes à revoir");
    }

    @Test
    void lesCodesSontUniquesEntreFormations() throws Exception {
        maquetteConforme(formation("LINFO", 1), "A");
        String unite = lire(scolarite, get(API + "/formations")).get(0).get("uniteId").asText();
        String autre = creer(scolarite, "/formations", formationDto(unite, "LMATH", 1)).get("id").asText();
        String id = creer(responsable, "/maquettes", Map.of("formationId", autre, "promotion", "2026-2027")).get("id").asText();
        appeler(responsable, post(API + "/maquettes/" + id + "/ue"), ue("ueA", 30, "FONDAMENTALE", null))
                .andExpect(status().isConflict());
    }

    @Test
    void chaqueRoleGardeSesDroits() throws Exception {
        String formation = formation("LINFO", 1);
        appeler(responsable, post(API + "/unites"), Map.of("type", "FACULTE", "code", "X", "intitule", "X"))
                .andExpect(status().isForbidden());
        appeler(scolarite, post(API + "/maquettes"), Map.of("formationId", formation, "promotion", "2026"))
                .andExpect(status().isForbidden());
        String id = maquetteConforme(formation, "A");
        appeler(responsable, post(API + "/maquettes/" + id + "/soumettre"), null).andExpect(status().isOk());
        appeler(responsable, post(API + "/maquettes/" + id + "/valider"), null).andExpect(status().isForbidden());
        appeler(null, get(API + "/unites"), null).andExpect(status().isUnauthorized());
    }

    @Test
    void uneUniversiteNeVoitPasLesDonneesDUneAutre() throws Exception {
        UUID autre = UUID.randomUUID();
        UUID unite = UUID.randomUUID();
        UUID formation = UUID.randomUUID();
        UUID maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO etablissement (id, nom, adresse, profil) VALUES (?, 'Université D (test)', 'Sikasso', 'UNIVERSITE')", autre);
        jdbc.update("INSERT INTO univ_unite (id, etablissement_id, type, code, intitule) VALUES (?, ?, 'FACULTE', 'FST', 'Sciences')", unite, autre);
        jdbc.update("INSERT INTO univ_formation (id, etablissement_id, unite_id, code, intitule, diplome, nombre_semestres) "
                + "VALUES (?, ?, ?, 'SECRET', 'Autre', 'LICENCE', 6)", formation, autre, unite);
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion) VALUES (?, ?, ?, 1, '2026')",
                maquette, autre, formation);

        assertThat(lire(direction, get(API + "/formations"))).isEmpty();
        appeler(direction, get(API + "/maquettes/" + maquette), null).andExpect(status().isForbidden());
        appeler(direction, delete(API + "/formations/" + formation), null).andExpect(status().isForbidden());
        appeler(direction, post(API + "/maquettes/" + maquette + "/dupliquer"), Map.of("promotion", "x")).andExpect(status().isForbidden());

        // La suppression d'une université emporte sa structure et ses maquettes.
        jdbc.update("DELETE FROM etablissement WHERE id = ?", autre);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_maquette WHERE etablissement_id = ?", Long.class, autre)).isZero();
    }

    // --- Aides ---

    private String formation(String code, int semestres) throws Exception {
        String faculte = creer(scolarite, "/unites",
                Map.of("type", "FACULTE", "code", "FST", "intitule", "Sciences et techniques")).get("id").asText();
        String departement = creer(scolarite, "/unites", Map.of("type", "DEPARTEMENT", "parentId", faculte,
                "code", "INFO", "intitule", "Informatique")).get("id").asText();
        return creer(scolarite, "/formations", formationDto(departement, code, semestres)).get("id").asText();
    }

    private static Map<String, Object> formationDto(String unite, String code, int semestres) {
        return Map.of("uniteId", unite, "code", code, "intitule", "Licence " + code, "diplome", "LICENCE",
                "nombreSemestres", semestres);
    }

    /** Maquette d'un semestre : une UE de 30 crédits et un EC. */
    private String maquetteConforme(String formation, String suffixe) throws Exception {
        String id = creer(responsable, "/maquettes", Map.of("formationId", formation, "promotion", "2026-2027")).get("id").asText();
        JsonNode avecUe = creer(responsable, "/maquettes/" + id + "/ue", ue("UE" + suffixe, 30, "FONDAMENTALE", null));
        JsonNode complete = creer(responsable, "/maquettes/ue/" + avecUe.at("/semestres/0/ues/0/ue/id").asText() + "/ec",
                Map.of("code", "EC" + suffixe, "intitule", "Algorithmique", "coefficient", 2,
                        "heuresCm", 20, "heuresTd", 15, "heuresTp", 10, "heuresTpe", 30));
        assertThat(complete.get("anomalies")).isEmpty();
        assertThat(complete.get("heuresTotal").asInt()).isEqualTo(75);
        return id;
    }

    private static Map<String, Object> ue(String code, int credits, String nature, String groupe) {
        Map<String, Object> ue = new HashMap<>(Map.of("semestre", 1, "code", code, "intitule", "UE " + code,
                "nature", nature, "credits", credits));
        ue.put("groupeOption", groupe);
        return ue;
    }

    private static Map<String, Object> regles(int seuil, int controleContinu, int examen) {
        return Map.of("promotion", "2026-2027", "creditsParSemestre", 30, "poidsControleContinu", controleContinu,
                "poidsExamen", examen, "seuilValidation", seuil, "compensationEntreUe", false);
    }

    private JsonNode creer(String jeton, String chemin, Object corps) throws Exception {
        return objectMapper.readTree(appeler(jeton, post(API + chemin), corps).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private JsonNode lire(String jeton, MockHttpServletRequestBuilder requete) throws Exception {
        return objectMapper.readTree(appeler(jeton, requete, null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private ResultActions appeler(String jeton, MockHttpServletRequestBuilder requete, Object corps) throws Exception {
        if (jeton != null) {
            requete.header("Authorization", jeton);
        }
        if (corps != null) {
            requete.contentType("application/json").content(objectMapper.writeValueAsString(corps));
        }
        return mockMvc.perform(requete);
    }

    private String jetonDe(String login) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, "Password123!"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(reponse).get("token").asText();
    }
}
