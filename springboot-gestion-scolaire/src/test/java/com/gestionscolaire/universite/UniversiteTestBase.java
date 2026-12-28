package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Comptes, données de départ et appels communs aux tests de l'espace université. */
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/universite-c.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
abstract class UniversiteTestBase extends BaseIntegrationTest {

    protected static final String API = "/api/universite";
    protected static final UUID UNIVERSITE = UUID.fromString("cccc0000-0000-0000-0000-00000000e7ab");

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbc;

    protected String direction;
    protected String responsable;
    protected String scolarite;

    @BeforeEach
    void preparer() throws Exception {
        for (String table : new String[]{"univ_archive_dossier", "univ_fusion", "univ_sanction", "univ_modification_identite", "univ_piece_etudiant", "univ_coordonnees", "univ_reglage_dossier", "univ_garant", "univ_reglage_garant", "univ_message", "univ_annonce", "univ_modele_message", "univ_reglage_message", "univ_limite_compte", "univ_devoir_depot", "univ_devoir", "univ_cahier_texte", "univ_support", "univ_reglage_cours", "univ_reservation", "univ_pret", "univ_exemplaire", "univ_ouvrage", "univ_reglage_bibliotheque", "univ_soutenance_membre", "univ_soutenance", "univ_memoire_version", "univ_memoire_rendez_vous", "univ_memoire", "univ_stage", "univ_entreprise", "univ_reglage_stage",
                "univ_demande", "univ_type_demande", "univ_reglage_demande", "univ_document_officiel", "univ_quitus", "univ_semestre_reconnu", "univ_modele_document", "univ_reglage_diplome", "univ_releve", "univ_pv_ligne", "univ_pv", "univ_jury_decision", "univ_jury_point", "univ_jury_membre", "univ_jury",
                "univ_seconde_note", "univ_double_correction", "univ_examen_place", "univ_examen", "univ_correction_note", "univ_note", "univ_evaluation", "univ_controle_notes", "univ_reglage_evaluation", "univ_justificatif", "univ_seance", "univ_affectation", "univ_jour_ferie", "univ_indisponibilite", "univ_depart", "univ_groupe_membre", "univ_equivalence", "univ_inscription_ue", "univ_relance", "univ_remise", "univ_echeance", "univ_paiement_mobile", "univ_versement", "univ_caisse", "univ_tranche", "univ_reglage_finance", "univ_inscription",
                "univ_candidature_piece", "univ_candidature", "univ_campagne_piece", "univ_campagne", "univ_groupe",
                "univ_tarif", "univ_periode", "univ_annee", "univ_syllabus", "univ_ec", "univ_ue", "univ_maquette", "univ_formation"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("DELETE FROM univ_unite WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM univ_unite");
        jdbc.update("DELETE FROM eleve WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("UPDATE etablissement SET annee_scolaire_active_id = NULL WHERE id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM annee_scolaire WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM salle WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM enseignant WHERE etablissement_id = ?", UNIVERSITE);
        direction = jetonDe("admin.univc");
        responsable = jetonDe("resp.univc");
        scolarite = jetonDe("scol.univc");
    }

    protected String formation(String code, int semestres) throws Exception {
        String faculte = creer(scolarite, "/unites",
                Map.of("type", "FACULTE", "code", "FST", "intitule", "Sciences et techniques")).get("id").asText();
        String departement = creer(scolarite, "/unites", Map.of("type", "DEPARTEMENT", "parentId", faculte,
                "code", "INFO", "intitule", "Informatique")).get("id").asText();
        return creer(scolarite, "/formations", formationDto(departement, code, semestres)).get("id").asText();
    }

    protected static Map<String, Object> formationDto(String unite, String code, int semestres) {
        return Map.of("uniteId", unite, "code", code, "intitule", "Licence " + code, "diplome", "LICENCE",
                "nombreSemestres", semestres);
    }

    /** Maquette d'un semestre : une UE de 30 crédits et un EC. */
    protected String maquetteConforme(String formation, String suffixe) throws Exception {
        String id = creer(responsable, "/maquettes", Map.of("formationId", formation, "promotion", "2026-2027")).get("id").asText();
        JsonNode avecUe = creer(responsable, "/maquettes/" + id + "/ue", ue("UE" + suffixe, 30, "FONDAMENTALE", null));
        JsonNode complete = creer(responsable, "/maquettes/ue/" + avecUe.at("/semestres/0/ues/0/ue/id").asText() + "/ec",
                Map.of("code", "EC" + suffixe, "intitule", "Algorithmique", "coefficient", 2,
                        "heuresCm", 20, "heuresTd", 15, "heuresTp", 10, "heuresTpe", 30));
        assertThat(complete.get("anomalies")).isEmpty();
        assertThat(complete.get("heuresTotal").asInt()).isEqualTo(75);
        return id;
    }

    protected static Map<String, Object> ue(String code, int credits, String nature, String groupe) {
        Map<String, Object> ue = new HashMap<>(Map.of("semestre", 1, "code", code, "intitule", "UE " + code,
                "nature", nature, "credits", credits));
        ue.put("groupeOption", groupe);
        return ue;
    }

    protected static Map<String, Object> regles(int seuil, int controleContinu, int examen) {
        return Map.of("promotion", "2026-2027", "evaluation", reglesDeCalcul(seuil, controleContinu, examen));
    }

    /** Règles par défaut du cahier des charges, à compléter selon le test. */
    protected static Map<String, Object> reglesDeCalcul(int seuil, int controleContinu, int examen) {
        Map<String, Object> regles = new HashMap<>(Map.of("creditsParSemestre", 30, "poidsControleContinu", controleContinu, "poidsExamen", examen, "seuilValidation", seuil,
                "compensationDansUe", true, "compensationEntreUe", false, "absenceJustifiee", "A_REMPLACER", "ecConserves", true));
        regles.putAll(Map.of("rattrapageRemplace", "EXAMEN", "noteRetenue", "MEILLEURE", "arrondi", "CENTIEME"));
        return regles;
    }

    protected JsonNode creer(String jeton, String chemin, Object corps) throws Exception {
        return objectMapper.readTree(appeler(jeton, post(API + chemin), corps).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray());
    }

    protected JsonNode lire(String jeton, MockHttpServletRequestBuilder requete) throws Exception {
        return objectMapper.readTree(appeler(jeton, requete, null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    protected ResultActions appeler(String jeton, MockHttpServletRequestBuilder requete, Object corps) throws Exception {
        if (jeton != null) {
            requete.header("Authorization", jeton);
        }
        if (corps != null) {
            requete.contentType("application/json").content(objectMapper.writeValueAsString(corps));
        }
        return mockMvc.perform(requete);
    }

    protected String jetonDe(String login) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, "Password123!"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(reponse).get("token").asText();
    }

    /** Les espèces ne sont reçues que dans une caisse ouverte. */
    protected void ouvrirCaisse(String jeton, long fond) throws Exception {
        appeler(jeton, post(API + "/finances/caisse"), Map.of("fond", fond)).andExpect(status().isCreated());
    }
}
