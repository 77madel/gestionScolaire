package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sorties, suspensions et réintégrations (EF-DOS-05, EF-DOS-06, PR-09, PR-10, SR-12, SR-13). */
@Tag("universite")
class DepartApiTest extends UniversiteTestBase {

    private static final LocalDate JOUR = LocalDate.now();
    private static final LocalDate INSCRIT_LE = JOUR.minusDays(10);
    private static final String DEPARTS = API + "/departs";
    private static final String CODE = "AAAA-BBBB-CCCC";

    private UUID annee;
    private UUID awa;
    private UUID inscription;
    private String groupe;

    /** Awa est inscrite, a une carte et une place dans un groupe. */
    @BeforeEach
    void preparerInscription() throws Exception {
        UUID formation = UUID.fromString(formation("LINFO", 4));
        LocalDate debut = JOUR.minusDays(20);
        annee = UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1),
                "dateDebut", debut.toString(), "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText());
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", annee);
        jdbc.update("UPDATE etablissement SET annee_scolaire_active_id = ? WHERE id = ?", annee, UNIVERSITE);
        UUID maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, formation);
        awa = UUID.randomUUID();
        jdbc.update("INSERT INTO eleve (id, etablissement_id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, "
                + "date_inscription_initiale) VALUES (?, ?, 'T-0001', 'Diallo', 'Awa', '2004-05-06', 'F', 'ACTIF', 'VALIDE', ?)", awa, UNIVERSITE, INSCRIT_LE);
        inscription = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, "
                + "date_inscription, justification, montant, minimum, validee_le) VALUES (?, ?, ?, ?, ?, ?, 1, 'REPRISE', 'VALIDEE', ?, 'Reprise', 50000, 20000, now())",
                inscription, UNIVERSITE, annee, formation, maquette, awa, INSCRIT_LE);
        jdbc.update("INSERT INTO univ_carte (etablissement_id, inscription_id, version, code, etat, contenu, editee_le) VALUES (?, ?, 1, ?, 'ACTIVE', '', now())",
                UNIVERSITE, inscription, CODE);
        groupe = creer(scolarite, "/groupes", Map.of("anneeId", annee, "formationId", formation, "semestre", 1, "type", "TD", "code", "TD1",
                "capacite", 30)).get("id").asText();
        appeler(scolarite, post(API + "/groupes/" + groupe + "/membres"), Map.of("inscriptionId", inscription)).andExpect(status().isOk());
    }

    @Test
    void uneSortieProduitTousSesEffets() throws Exception {
        String depart = depart(sortie("ABANDON", JOUR));
        assertThat(jdbc.queryForObject("SELECT statut_scolarite FROM eleve WHERE id = ?", String.class, awa)).isEqualTo("SORTI");
        assertThat(etatCarte()).isEqualTo("SORTI");
        assertThat(actifs()).isZero();
        assertAbsente();
        enregistrer(scolarite, sortie("TRANSFERT", JOUR)).andExpect(status().isConflict());

        // Réintégrée, elle retrouve son inscription, mais l'ancienne carte reste annulée et sa place est à redonner.
        retour(direction, depart, JOUR).andExpect(status().isOk());
        retour(direction, depart, JOUR).andExpect(status().isConflict());
        assertThat(actifs()).isEqualTo(1);
        assertThat(etatCarte()).isEqualTo("ANNULEE");
        assertThat(lire(scolarite, get(API + "/cartes?annee=" + annee)).at("/cartes/0/suivi").asText()).isEqualTo("A_IMPRIMER");
        assertThat(lire(scolarite, get(API + "/groupes/" + groupe)).get("sansGroupe")).hasSize(1);
        appeler(scolarite, get(API + "/inscriptions/" + inscription + "/certificat"), null).andExpect(status().isOk());
        assertThat(lire(scolarite, get(DEPARTS)).at("/0/dateRetour").asText()).isEqualTo(JOUR.toString());
    }

    @Test
    void uneSuspensionDureJusquAuRetourDecide() throws Exception {
        String depart = depart(suspension(JOUR.minusDays(5), JOUR.minusDays(1)));
        // Le terme prévu est passé, mais personne n'a décidé du retour.
        assertThat(etatCarte()).isEqualTo("SUSPENDU");
        assertThat(actifs()).isZero();
        assertAbsente();
        retour(direction, depart, JOUR.minusDays(6)).andExpect(status().isConflict());
        retour(direction, depart, JOUR.plusDays(1)).andExpect(status().isConflict());
        retour(direction, depart, JOUR).andExpect(status().isOk());
        assertThat(etatCarte()).isEqualTo("VALABLE");
        assertThat(actifs()).isEqualTo(1);
        // Un nouveau départ ne peut pas précéder ce retour.
        assertThat(lire(scolarite, get(DEPARTS + "/etudiant?matricule=T-0001")).get("dateMin").asText()).isEqualTo(JOUR.toString());
        enregistrer(scolarite, sortie("ABANDON", JOUR.minusDays(1))).andExpect(status().isConflict());
    }

    @Test
    void lesDatesEtLesMotifsSontVerifies() throws Exception {
        enregistrer(scolarite, sortie("ABANDON", INSCRIT_LE.minusDays(1))).andExpect(status().isConflict());
        enregistrer(scolarite, sortie("ABANDON", JOUR.plusDays(1))).andExpect(status().isConflict());
        enregistrer(scolarite, sortie(null, JOUR)).andExpect(status().isConflict());
        enregistrer(scolarite, suspension(JOUR, null)).andExpect(status().isConflict());
        enregistrer(scolarite, suspension(JOUR, JOUR)).andExpect(status().isConflict());
        enregistrer(scolarite, suspension(JOUR, JOUR.plusYears(4))).andExpect(status().isConflict());
        Map<String, Object> sansDecision = sortie("ABANDON", JOUR);
        sansDecision.put("decision", " ");
        enregistrer(scolarite, sansDecision).andExpect(status().isBadRequest());
        appeler(scolarite, get(DEPARTS + "/etudiant?matricule=INCONNU"), null).andExpect(status().isConflict());
        assertThat(lire(scolarite, get(DEPARTS))).isEmpty();
    }

    @Test
    void lExclusionEtLeRetourReviennentALaDirection() throws Exception {
        enregistrer(scolarite, sortie("EXCLUSION", JOUR)).andExpect(status().isConflict());
        enregistrer(responsable, sortie("ABANDON", JOUR)).andExpect(status().isForbidden());
        String depart = objectMapper.readTree(enregistrer(direction, sortie("EXCLUSION", JOUR)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray()).get("id").asText();
        retour(scolarite, depart, JOUR).andExpect(status().isForbidden());
    }

    @Test
    void leCompteDeLEtudiantSeFermePuisSeRouvre() throws Exception {
        UUID compte = UUID.randomUUID();
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Diallo', 'Awa', ?, 'x', 'ELEVE', true, now())", compte, UNIVERSITE, "awa-" + compte);
        jdbc.update("UPDATE eleve SET utilisateur_id = ? WHERE id = ?", compte, awa);
        String depart = depart(sortie("ABANDON", JOUR));
        assertThat(ouvert(compte)).isFalse();
        retour(direction, depart, JOUR).andExpect(status().isOk());
        assertThat(ouvert(compte)).isTrue();
        // Transférée, elle garde l'accès à ses documents.
        depart(sortie("TRANSFERT", JOUR));
        assertThat(ouvert(compte)).isTrue();
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE id = ?", awa);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compte);
    }

    // --- Aides ---

    /** Ni groupe, ni carte à imprimer, ni liste nominative, ni certificat, ni réinscription. */
    private void assertAbsente() throws Exception {
        JsonNode detail = lire(scolarite, get(API + "/groupes/" + groupe));
        assertThat(detail.get("membres")).isEmpty();
        assertThat(detail.get("sansGroupe")).isEmpty();
        assertThat(lire(scolarite, get(API + "/cartes?annee=" + annee)).get("cartes")).isEmpty();
        appeler(scolarite, post(API + "/cartes"), Map.of("inscriptions", List.of(inscription))).andExpect(status().isConflict());
        appeler(scolarite, get(API + "/inscriptions/" + inscription + "/certificat"), null).andExpect(status().isConflict());
        byte[] liste = appeler(scolarite, get(API + "/inscriptions/liste?annee=" + annee), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(liste))) {
            assertThat(classeur.getSheetAt(0).getLastRowNum()).isZero();
        }
        // Son inscription reste au dossier.
        assertThat(lire(scolarite, get(API + "/inscriptions?annee=" + annee)).at("/lignes/0/situation").asText()).isIn("SORTI", "SUSPENDU");
        LocalDate suivante = JOUR.minusDays(20).plusDays(331);
        UUID autre = UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", suivante.getYear() + "-" + (suivante.getYear() + 1),
                "dateDebut", suivante.toString(), "dateFin", suivante.plusDays(300).toString())).at("/annee/id").asText());
        assertThat(lire(scolarite, get(API + "/reinscriptions?annee=" + autre))).isEmpty();
    }

    private Map<String, Object> sortie(String motif, LocalDate date) {
        Map<String, Object> dto = new HashMap<>(Map.of("eleveId", awa, "type", "SORTIE", "dateEffet", date.toString(), "decision", "Lettre du jour"));
        dto.put("motif", motif);
        return dto;
    }

    private Map<String, Object> suspension(LocalDate date, LocalDate retourPrevu) {
        Map<String, Object> dto = new HashMap<>(Map.of("eleveId", awa, "type", "SUSPENSION", "dateEffet", date.toString(), "decision", "Raison médicale"));
        dto.put("retourPrevu", retourPrevu == null ? null : retourPrevu.toString());
        return dto;
    }

    private ResultActions enregistrer(String jeton, Map<String, Object> dto) throws Exception {
        return appeler(jeton, post(DEPARTS), dto);
    }

    private String depart(Map<String, Object> dto) throws Exception {
        return creer(scolarite, "/departs", dto).get("id").asText();
    }

    private ResultActions retour(String jeton, String depart, LocalDate date) throws Exception {
        return appeler(jeton, post(DEPARTS + "/" + depart + "/retour"), Map.of("date", date.toString(), "decision", "Accord de la direction"));
    }

    private String etatCarte() throws Exception {
        return lire(null, get("/api/public/cartes/" + CODE)).get("etat").asText();
    }

    private long actifs() throws Exception {
        return lire(scolarite, get(API + "/tableau-de-bord")).get("etudiantsActifs").asLong();
    }

    private boolean ouvert(UUID compte) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT statut_actif FROM utilisateur WHERE id = ?", Boolean.class, compte));
    }
}
