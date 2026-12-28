package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Réinscription en ligne d'un étudiant déjà connu (EF-INS-05, EF-INS-02). */
@Tag("universite")
class ReinscriptionEnLigneApiTest extends UniversiteTestBase {

    private static final LocalDate JOUR = LocalDate.now();
    private static final String REINSCRIPTIONS = API + "/reinscriptions";
    private static final String PUBLIC = "/api/public/reinscriptions/" + UNIVERSITE;

    private String formation;
    private String annee;
    private UUID maquette;
    private UUID awa;
    private UUID issa;

    /** Awa sort de première année ; Issa sort de deuxième et dernière année. */
    @BeforeEach
    void preparerAnnees() throws Exception {
        formation = formation("LINFO", 4);
        LocalDate debut = JOUR.minusDays(20);
        String precedente = annee(debut.minusYears(1));
        annee = annee(debut);
        maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, UUID.fromString(formation));
        for (int niveau = 1; niveau <= 2; niveau++) {
            appeler(direction, put(API + "/annees/" + annee + "/tarifs"), Map.of("formationId", formation, "niveau", niveau,
                    "montant", 50000, "minimum", 20000)).andExpect(status().isOk());
        }
        awa = etudiant("T-0001", "Diallo", "Awa", precedente, 1);
        issa = etudiant("T-0002", "Sow", "Issa", precedente, 2);
    }

    @Test
    void lEtudiantConfirmeSaReinscriptionSansCompte() throws Exception {
        assertThat(lire(scolarite, get(REINSCRIPTIONS + "?annee=" + annee))).hasSize(2);
        String id = autoriser(true, awa).at("/0/reinscriptionId").asText();
        appeler(null, avec(get(PUBLIC), "T-0001", "AAAA-AAAA-AAAA"), null).andExpect(status().isConflict());

        String ancien = nouveauCode(id);
        String code = nouveauCode(id);
        appeler(null, avec(get(PUBLIC), "T-0001", ancien), null).andExpect(status().isConflict());
        appeler(null, avec(get(PUBLIC), "T-0002", code), null).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT code_empreinte FROM univ_reinscription", String.class)).doesNotContain(code);

        JsonNode dossier = lire(null, avec(get(PUBLIC), "T-0001", code.toLowerCase()));
        assertThat(dossier.get("niveau").asInt()).isEqualTo(2);
        assertThat(dossier.get("passage").asBoolean()).isTrue();
        assertThat(dossier.get("ouverte").asBoolean()).isTrue();
        assertThat(dossier.get("minimum").asLong()).isEqualTo(20000);

        // Un refus n'enregistre rien.
        confirmer("T-0001", code, Map.of("telephone", "12")).andExpect(status().isConflict());
        confirmer("T-0001", code, Map.of("telephone", "76000001", "garantNom", "Moussa Diallo")).andExpect(status().isConflict());
        assertThat(lire(scolarite, get(API + "/inscriptions?annee=" + annee)).get("lignes")).isEmpty();

        Map<String, Object> coordonnees = new HashMap<>(Map.of("telephone", "+223 76 00 00 01", "adresse", "Kalaban Coura"));
        confirmer("T-0001", code, coordonnees).andExpect(status().isOk());
        confirmer("T-0001", code, coordonnees).andExpect(status().isConflict());

        JsonNode suivi = lire(null, avec(get(PUBLIC), "T-0001", code));
        assertThat(suivi.get("statut").asText()).isEqualTo("EN_ATTENTE");
        assertThat(suivi.at("/coordonnees/telephone").asText()).isEqualTo("76000001");
        assertThat(suivi.at("/coordonnees/adresse").asText()).isEqualTo("Kalaban Coura");
        appeler(null, avec(get(PUBLIC + "/certificat"), "T-0001", code), null).andExpect(status().isConflict());

        // La suite est celle de toute inscription : versement, validation, certificat.
        String inscription = lire(scolarite, get(API + "/inscriptions?annee=" + annee)).at("/lignes/0/id").asText();
        JsonNode detail = lire(scolarite, get(API + "/inscriptions/" + inscription));
        assertThat(detail.get("type").asText()).isEqualTo("PASSAGE");
        assertThat(detail.get("telephone").asText()).isEqualTo("76000001");
        ouvrirCaisse(scolarite, 0);
        appeler(scolarite, post(API + "/inscriptions/" + inscription + "/versements"), Map.of("montant", 20000, "mode", "ESPECES"))
                .andExpect(status().isCreated());
        appeler(scolarite, post(API + "/inscriptions/" + inscription + "/valider"), null).andExpect(status().isOk());
        appeler(null, avec(get(PUBLIC + "/certificat"), "T-0001", code), null).andExpect(status().isOk());

        appeler(scolarite, delete(REINSCRIPTIONS + "/" + id), null).andExpect(status().isConflict());
        autorisation(true, JOUR, awa).andExpect(status().isConflict());

        // Inscription annulée : l'étudiant ne la refait pas seul, la scolarité doit décider de nouveau.
        appeler(direction, post(API + "/inscriptions/" + inscription + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isOk());
        assertThat(lire(null, avec(get(PUBLIC), "T-0001", code)).get("statut").asText()).isEqualTo("ANNULEE");
        confirmer("T-0001", code, coordonnees).andExpect(status().isConflict());
        autoriser(false, awa);
        confirmer("T-0001", code, coordonnees).andExpect(status().isOk());
        assertThat(lire(null, avec(get(PUBLIC), "T-0001", code)).get("niveau").asInt()).isEqualTo(1);
    }

    @Test
    void laDecisionRespecteLeParcours() throws Exception {
        // Issa a fini son cycle : pas de passage, et Awa n'est pas autorisée non plus puisque tout est refusé ensemble.
        autorisation(true, JOUR, awa, issa).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM univ_reinscription", Long.class)).isZero();
        autorisation(true, JOUR.minusDays(1), awa).andExpect(status().isConflict());
        autorisation(true, JOUR.plusYears(2), awa).andExpect(status().isConflict());
        JsonNode attendus = autoriser(false, issa);
        assertThat(attendus.at("/1/derniereAnneeDuCycle").asBoolean()).isTrue();
        assertThat(attendus.at("/1/niveau").asInt()).isEqualTo(2);
        appeler(scolarite, delete(REINSCRIPTIONS + "/" + attendus.at("/1/reinscriptionId").asText()), null).andExpect(status().isNoContent());
        assertThat(lire(scolarite, get(REINSCRIPTIONS + "?annee=" + annee)).at("/1/reinscriptionId").isNull()).isTrue();
    }

    @Test
    void laDecisionDuJurySImpose() throws Exception {
        UUID jury = UUID.randomUUID();
        UUID pv = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) SELECT ?, ?, annee_id, formation_id, 2, 1, 'SIGNE', "
                + "(SELECT id FROM utilisateur WHERE login = 'resp.univc') FROM univ_inscription WHERE eleve_id = ?", jury, UNIVERSITE, awa);
        jdbc.update("INSERT INTO univ_pv (id, etablissement_id, jury_id, version, numero, entete, signe_le, en_vigueur) VALUES (?, ?, ?, 1, 'PV-1', '{}', now(), true)", pv, UNIVERSITE, jury);
        jdbc.update("INSERT INTO univ_pv_ligne (etablissement_id, pv_id, inscription_id, eleve_id, decision, detail) SELECT ?, ?, id, eleve_id, 'AJOURNE', '{}' FROM univ_inscription WHERE eleve_id = ?",
                UNIVERSITE, pv, awa);
        assertThat(objectMapper.readTree(autorisation(true, JOUR, awa).andExpect(status().isConflict()).andReturn().getResponse().getContentAsByteArray()).get("message").asText())
                .contains("Ajourné");
        jdbc.update("UPDATE univ_pv_ligne SET decision = 'EXCLUSION'");
        autorisation(false, JOUR, awa).andExpect(status().isConflict());
        jdbc.update("UPDATE univ_pv_ligne SET decision = 'DETTE'");
        autoriser(true, awa);
    }

    @Test
    void apresLaDateLimiteLEtudiantNeConfirmePlus() throws Exception {
        String code = nouveauCode(autoriser(true, awa).at("/0/reinscriptionId").asText());
        jdbc.update("UPDATE univ_reinscription SET limite = ?", JOUR.minusDays(1));
        assertThat(lire(null, avec(get(PUBLIC), "T-0001", code)).get("ouverte").asBoolean()).isFalse();
        confirmer("T-0001", code, Map.of("telephone", "76000001")).andExpect(status().isConflict());
    }

    @Test
    void lesCodesSontRemisDansUnClasseur() throws Exception {
        String id = autoriser(true, awa).at("/0/reinscriptionId").asText();
        byte[] contenu = appeler(scolarite, post(REINSCRIPTIONS + "/codes"), Map.of("ids", List.of(id))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(contenu))) {
            var ligne = classeur.getSheetAt(0).getRow(1);
            appeler(null, avec(get(PUBLIC), ligne.getCell(0).getStringCellValue(), ligne.getCell(5).getStringCellValue()), null)
                    .andExpect(status().isOk());
        }
        assertThat(lire(scolarite, get(REINSCRIPTIONS + "?annee=" + annee)).at("/0/codeRemis").asBoolean()).isTrue();
    }

    @Test
    void seuleLaScolariteDecide() throws Exception {
        String id = autoriser(true, awa).at("/0/reinscriptionId").asText();
        appeler(responsable, get(REINSCRIPTIONS + "?annee=" + annee), null).andExpect(status().isOk());
        appeler(responsable, post(REINSCRIPTIONS + "/" + id + "/nouveau-code"), null).andExpect(status().isForbidden());
        appeler(responsable, post(REINSCRIPTIONS + "/codes"), Map.of("ids", List.of(id))).andExpect(status().isForbidden());
        appeler(null, get(REINSCRIPTIONS + "?annee=" + annee), null).andExpect(status().is4xxClientError());
        // Une autre université, ou une école, n'atteint pas ces dossiers.
        String ailleurs = jdbc.queryForObject("SELECT CAST(id AS text) FROM etablissement WHERE id <> ? LIMIT 1", String.class, UNIVERSITE);
        appeler(null, avec(get("/api/public/reinscriptions/" + ailleurs), "T-0001", nouveauCode(id)), null).andExpect(status().is4xxClientError());
    }

    // --- Aides ---

    private String annee(LocalDate debut) throws Exception {
        String id = creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1), "dateDebut", debut.toString(),
                "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText();
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", UUID.fromString(id));
        return id;
    }

    private UUID etudiant(String matricule, String nom, String prenom, String anneeId, int niveau) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, "
                + "date_inscription_initiale) VALUES (?, ?, ?, ?, ?, '2004-05-06', 'F', 'ACTIF', 'VALIDE', ?)",
                id, UNIVERSITE, matricule, nom, prenom, JOUR.minusYears(1));
        jdbc.update("INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, "
                + "date_inscription, justification, montant, minimum) VALUES (?, ?, ?, ?, ?, ?, ?, 'REPRISE', 'VALIDEE', ?, 'Reprise', 50000, 20000)",
                UUID.randomUUID(), UNIVERSITE, UUID.fromString(anneeId), UUID.fromString(formation), maquette, id, niveau, JOUR.minusYears(1));
        return id;
    }

    private ResultActions autorisation(boolean passage, LocalDate limite, UUID... etudiants) throws Exception {
        return appeler(scolarite, post(REINSCRIPTIONS), Map.of("anneeId", annee, "passage", passage, "decision", "PV du jury",
                "limite", limite.toString(), "etudiants", List.of(etudiants).stream()
                        .map(e -> Map.of("eleveId", e.toString(), "formationId", formation)).toList()));
    }

    private JsonNode autoriser(boolean passage, UUID etudiant) throws Exception {
        return objectMapper.readTree(autorisation(passage, JOUR, etudiant).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private String nouveauCode(String id) throws Exception {
        return lire(scolarite, post(REINSCRIPTIONS + "/" + id + "/nouveau-code")).get("code").asText();
    }

    private ResultActions confirmer(String matricule, String code, Map<String, ?> coordonnees) throws Exception {
        return appeler(null, avec(post(PUBLIC + "/confirmer"), matricule, code), coordonnees);
    }

    private static MockHttpServletRequestBuilder avec(MockHttpServletRequestBuilder requete, String matricule, String code) {
        return requete.header("X-Etudiant-Matricule", matricule).header("X-Etudiant-Code", code);
    }
}
