package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compte limité à une faculté, un département ou une formation (EF-SEC-05). */
@Tag("universite")
class PerimetreApiTest extends UniversiteTestBase {

    private static final String DROITS = API + "/securite/droits";

    /** Tables dont l'identifiant ne dit rien d'une formation : réglages, personnes, lieux, et ce qui ne s'ouvre qu'avec un droit sur toute l'université. Une séance est située par ses groupes. */
    private static final List<String> SANS_FORMATION = List.of("univ_caisse", "univ_contrat", "univ_droit_temporaire", "univ_entreprise", "univ_etat_ligne", "univ_etat_vacation", "univ_exemplaire",
            "univ_fond_document", "univ_fusion", "univ_indisponibilite", "univ_jour_ferie", "univ_limite_compte", "univ_modele_document", "univ_modele_etat", "univ_modele_message", "univ_ouvrage", "univ_paiement_mobile", "univ_piece_enseignant",
            "univ_pret", "univ_regle_service", "univ_reservation", "univ_role", "univ_seance", "univ_signature", "univ_taux_vacation", "univ_tranche", "univ_type_demande", "univ_unite");

    private String faculte;
    private String informatique;
    private String droit;
    private String maquetteInformatique;
    private String maquetteDroit;

    @BeforeEach
    void deuxFacultes() throws Exception {
        informatique = formation("LINFO", 1);
        faculte = lire(direction, get(API + "/unites")).findParents("code").stream().filter(u -> u.get("code").asText().equals("FST")).findFirst().orElseThrow().get("id").asText();
        String autre = creer(scolarite, "/unites", Map.of("type", "FACULTE", "code", "FDR", "intitule", "Droit")).get("id").asText();
        droit = creer(scolarite, "/formations", formationDto(autre, "LDROIT", 1)).get("id").asText();
        maquetteInformatique = maquetteConforme(informatique, "1");
        maquetteDroit = maquetteConforme(droit, "2");
    }

    @AfterEach
    @BeforeEach
    void sansReglage() {
        jdbc.update("DELETE FROM univ_limite_compte");
        jdbc.update("DELETE FROM univ_droit_temporaire");
        jdbc.update("DELETE FROM univ_role_compte");
        jdbc.update("DELETE FROM univ_role");
    }

    @Test
    void uneFaculteLimiteLesListesEtLesFiches() throws Exception {
        limiter("resp.univc", List.of(faculte), List.of()).andExpect(status().isOk());

        assertThat(lire(responsable, get(API + "/mon-perimetre")).get(0).asText()).isEqualTo("Sciences et techniques");
        assertThat(lire(responsable, get(API + "/formations")).findValuesAsText("code")).containsExactly("LINFO");
        assertThat(lire(responsable, get(API + "/unites")).findValuesAsText("code")).containsExactlyInAnyOrder("FST", "INFO");
        assertThat(lire(responsable, get(API + "/maquettes")).findValuesAsText("id")).containsExactly(maquetteInformatique);
        JsonNode accueil = lire(responsable, get(API + "/tableau-de-bord"));
        assertThat(accueil.get("formations").asInt()).isEqualTo(1);

        // Adresse, paramètre, corps, et identifiant écrit autrement.
        appeler(responsable, get(API + "/maquettes/" + maquetteInformatique), null).andExpect(status().isOk());
        appeler(responsable, get(API + "/maquettes/" + maquetteDroit), null).andExpect(status().isForbidden()).andExpect(jsonPath("$.erreur").value("Hors de votre périmètre"));
        appeler(responsable, get(URI.create(API + "/maquettes/" + maquetteDroit.replace("-", "%2D"))), null).andExpect(status().isForbidden());
        appeler(responsable, get(API + "/examens").param("annee", UUID.randomUUID().toString()).param("formation", droit).param("semestre", "1"), null).andExpect(status().isForbidden());
        appeler(responsable, post(API + "/maquettes"), Map.of("formationId", droit, "promotion", "2027-2028")).andExpect(status().isForbidden());
        appeler(responsable, post(API + "/maquettes/" + maquetteDroit + "/ue"), ue("X", 5, "FONDAMENTALE", null)).andExpect(status().isForbidden());
        creer(responsable, "/maquettes", Map.of("formationId", informatique, "promotion", "2027-2028"));

        // La direction et les autres comptes ne changent pas.
        assertThat(lire(direction, get(API + "/formations"))).hasSize(2);
        assertThat(lire(scolarite, get(API + "/formations"))).hasSize(2);

        limiter("resp.univc", List.of(), List.of()).andExpect(status().isOk());
        assertThat(lire(responsable, get(API + "/formations"))).hasSize(2);
        assertThat(lire(responsable, get(API + "/mon-perimetre"))).isEmpty();
        assertThat(jdbc.queryForList("SELECT nouvelle_valeur FROM journal_audit WHERE action = 'PERIMETRE_COMPTE' AND etablissement_id = ? ORDER BY date_action DESC LIMIT 2", String.class, UNIVERSITE))
                .containsExactly("resp.univc : toute l'université", "resp.univc : Sciences et techniques");
    }

    @Test
    void uneFormationLimiteLesEtudiants() throws Exception {
        UUID annee = UUID.randomUUID();
        jdbc.update("INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut, etablissement_id) VALUES (?, '2026-2027', '2026-10-01', '2027-07-31', 'ACTIVE', ?)", annee, UNIVERSITE);
        jdbc.update("INSERT INTO univ_annee (annee_id, etablissement_id, etat) VALUES (?, ?, 'OUVERTE')", annee, UNIVERSITE);
        String awa = inscrit(annee, "Awa", informatique, maquetteInformatique);
        String binta = inscrit(annee, "Binta", droit, maquetteDroit);
        limiter("scol.univc", List.of(), List.of(informatique)).andExpect(status().isOk());

        assertThat(lire(scolarite, get(API + "/inscriptions").param("annee", annee.toString())).findValuesAsText("prenom")).containsExactly("Awa");
        assertThat(lire(scolarite, get(API + "/inscriptions").param("annee", annee.toString()).param("recherche", "awa")).get("total").asInt()).isEqualTo(1);
        assertThat(lire(scolarite, get(API + "/inscriptions").param("annee", annee.toString()).param("recherche", "binta")).get("total").asInt()).isZero();
        assertThat(lire(scolarite, get(API + "/inscriptions").param("annee", annee.toString()).param("page", "1")).get("lignes")).isEmpty();
        assertThat(lire(scolarite, get(API + "/cartes").param("annee", annee.toString())).toString()).contains("Awa").doesNotContain("Binta");
        assertThat(lire(scolarite, get("/api/eleves")).get("content").findValuesAsText("prenom")).containsExactly("Awa");
        assertThat(lire(scolarite, get("/api/eleves").param("q", "binta")).get("content")).isEmpty();
        appeler(scolarite, get("/api/eleves/" + awa), null).andExpect(status().isOk());
        appeler(scolarite, get("/api/eleves/" + binta), null).andExpect(status().isForbidden());
        appeler(scolarite, get("/api/eleves/matricule/M-Binta"), null).andExpect(status().isForbidden());
        appeler(scolarite, get("/api/tuteurs"), null).andExpect(status().isForbidden());
        appeler(scolarite, get(API + "/departs/etudiant").param("matricule", "M-Binta"), null).andExpect(status().isConflict());
        assertThat(lire(scolarite, get(API + "/tableau-de-bord")).get("etudiantsActifs").asInt()).isEqualTo(1);
        assertThat(lire(direction, get(API + "/tableau-de-bord")).get("etudiantsActifs").asInt()).isEqualTo(2);
        assertThat(lire(scolarite, get(API + "/finances/situation").param("annee", annee.toString())).toString()).contains("Awa").doesNotContain("Binta");
        assertThat(lire(scolarite, get(API + "/statistiques/domaines/EFFECTIFS").param("annee", annee.toString())).toString()).contains("LINFO").doesNotContain("LDROIT");
        appeler(scolarite, get(API + "/statistiques/domaines/SALLES").param("annee", annee.toString()), null).andExpect(status().isConflict());
    }

    @Test
    void lesDroitsSurTouteLUniversiteNeSuiventPas() throws Exception {
        limiter("scol.univc", List.of(faculte), List.of()).andExpect(status().isOk());
        assertThat(lire(scolarite, get(API + "/mes-droits")).toString()).contains("INSCRIPTIONS_GERER").doesNotContain("DEPENSES_GERER", "STRUCTURE_GERER", "MOBILES_RAPPROCHER");
        appeler(scolarite, get("/api/depenses"), null).andExpect(status().isForbidden());
        appeler(scolarite, post(API + "/unites"), Map.of("type", "FACULTE", "code", "Z", "intitule", "Z")).andExpect(status().isForbidden());
        appeler(direction, post(DROITS + "/temporaires"), Map.of("utilisateurId", compte("scol.univc"), "droit", "DEPENSES_GERER", "jusquAu", java.time.LocalDate.now().toString(), "motif", "Essai"))
                .andExpect(status().isConflict());

        // Une unité qui limite un compte ne se supprime pas : le compte retrouverait toute l'université.
        String vide = creer(direction, "/unites", Map.of("type", "FACULTE", "code", "VID", "intitule", "Vide")).get("id").asText();
        limiter("scol.univc", List.of(vide), List.of()).andExpect(status().isOk());
        assertThat(lire(scolarite, get(API + "/formations"))).isEmpty();
        assertThat(lire(scolarite, get("/api/eleves")).get("content")).isEmpty();
        appeler(direction, delete(API + "/unites/" + vide), null).andExpect(status().isConflict());

        limiter("admin.univc", List.of(faculte), List.of()).andExpect(status().isConflict());
        appeler(scolarite, put(DROITS + "/comptes/" + compte("scol.univc") + "/perimetre"), Map.of("unites", List.of(), "formations", List.of())).andExpect(status().isForbidden());
    }

    /** Une table ajoutée plus tard doit être placée dans univ_localisation, ou déclarée ici sans formation. */
    @Test
    void chaqueTableEstLocalisee() {
        String vue = jdbc.queryForObject("SELECT pg_get_viewdef('univ_localisation'::regclass)", String.class);
        List<String> tables = jdbc.queryForList("SELECT c.table_name FROM information_schema.columns c JOIN information_schema.tables t ON t.table_name = c.table_name AND t.table_schema = c.table_schema "
                + "WHERE c.table_schema = 'public' AND c.table_name LIKE 'univ\\_%' AND c.column_name = 'id' AND t.table_type = 'BASE TABLE'", String.class);
        assertThat(tables).filteredOn(t -> !vue.contains(t + " ") && !vue.contains(t + ";") && !vue.contains(t + "\n") && !vue.contains(t + ")")).isSubsetOf(SANS_FORMATION);
        assertThat(tables).containsAll(SANS_FORMATION);
    }

    private ResultActions limiter(String login, List<String> unites, List<String> formations) throws Exception {
        return appeler(direction, put(DROITS + "/comptes/" + compte(login) + "/perimetre"), Map.of("unites", unites, "formations", formations));
    }

    private UUID compte(String login) {
        return jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", UUID.class, login);
    }

    private String inscrit(UUID annee, String prenom, String formation, String maquette) {
        UUID eleve = UUID.randomUUID();
        jdbc.update("INSERT INTO eleve (id, matricule, nom, prenom, sexe, date_naissance, statut_scolarite, statut_dossier, date_inscription_initiale, etablissement_id) "
                + "VALUES (?, ?, 'Test', ?, 'F', '2005-01-01', 'ACTIF', 'VALIDE', now(), ?)",
                eleve, "M-" + prenom, prenom, UNIVERSITE);
        jdbc.update("INSERT INTO univ_inscription (etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, justification, montant, minimum, validee_le) "
                + "VALUES (?, ?, ?::uuid, ?::uuid, ?, 1, 'REPRISE', 'VALIDEE', now(), 'Reprise', 50000, 20000, now())",
                UNIVERSITE, annee, formation, maquette, eleve);
        return eleve.toString();
    }
}
