package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Un semestre avec ses groupes, ses enseignants et ses salles, commun aux tests du planning et de l'appel. */
abstract class PlanningTestBase extends UniversiteTestBase {


    protected static final LocalDate JOUR = LocalDate.now();
    /** Les cours vont de quatre semaines avant à douze semaines après aujourd'hui. */
    protected static final LocalDate LUNDI = JOUR.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    protected static final LocalDate PASSE = LUNDI.minusWeeks(3);
    protected static final String PLANNING = API + "/planning";
    protected static final String MOT_DE_PASSE = "$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC";

    protected final UUID compteAwa = UUID.randomUUID();
    protected final UUID compteKeita = UUID.randomUUID();
    protected UUID annee;
    protected UUID formation;
    protected UUID ec;
    protected UUID maquette;
    protected UUID inscriptionAwa;
    protected UUID cm;
    protected UUID td1;
    protected UUID td2;
    protected UUID keita;
    protected UUID diarra;
    protected UUID grande;
    protected UUID petite;

    /** Awa est en CM et en TD1 ; Keita est chargé du CM, Diarra des TD. */
    @BeforeEach
    void preparerPlanning() throws Exception {
        formation = UUID.fromString(formation("LINFO", 4));
        LocalDate debut = JOUR.minusDays(60);
        annee = UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1),
                "dateDebut", debut.toString(), "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText());
        jdbc.update("UPDATE univ_annee SET etat = 'OUVERTE' WHERE annee_id = ?", annee);
        jdbc.update("INSERT INTO univ_periode (etablissement_id, annee_id, semestre, type, debut, fin) VALUES (?, ?, 1, 'COURS', ?, ?)",
                UNIVERSITE, annee, JOUR.minusWeeks(4), JOUR.plusWeeks(12));
        maquette = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')",
                maquette, UNIVERSITE, formation);
        ec = ec(maquette, "UE1", "Algorithmique", null);
        cm = groupe("CM", "CM1", 100);
        td1 = groupe("TD", "TD1", 30);
        td2 = groupe("TD", "TD2", 30);
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) VALUES "
                + "(?, ?, 'Diallo', 'Awa', 'awa.planning', ?, 'ELEVE', true, now()), (?, ?, 'Keita', 'Oumar', 'keita.planning', ?, 'ENSEIGNANT', true, now())",
                compteAwa, UNIVERSITE, MOT_DE_PASSE, compteKeita, UNIVERSITE, MOT_DE_PASSE);
        inscriptionAwa = etudiant("P-0001", "Diallo", "Awa", compteAwa);
        keita = enseignant("Keita", compteKeita);
        diarra = enseignant("Diarra", null);
        grande = salle("Amphi", 200);
        petite = salle("S12", 40);
        affecter(keita, cm).andExpect(status().isNoContent());
        affecter(diarra, td1, td2).andExpect(status().isNoContent());
    }

    @AfterEach
    void retirerComptes() {
        for (String table : new String[]{"univ_seconde_note", "univ_double_correction", "univ_modele_etat", "univ_reglage_statistique", "univ_etat_civil", "univ_enquete_commentaire", "univ_enquete_compte", "univ_enquete_participation", "univ_enquete", "univ_reglage_enquete", "univ_etat_ligne", "univ_etat_vacation", "univ_heure_validee", "univ_contrat", "univ_piece_enseignant", "univ_dossier_enseignant", "univ_taux_vacation", "univ_regle_service", "univ_reglage_vacation", "univ_devoir_depot", "univ_devoir", "univ_cahier_texte", "univ_support", "univ_reservation", "univ_pret", "univ_exemplaire", "univ_ouvrage", "univ_soutenance_membre", "univ_soutenance", "univ_memoire_version", "univ_memoire_rendez_vous", "univ_memoire", "univ_stage", "univ_demande", "univ_document_officiel", "univ_releve", "univ_pv_ligne", "univ_pv", "univ_jury"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("DELETE FROM univ_examen_place");
        jdbc.update("DELETE FROM univ_examen");
        jdbc.update("DELETE FROM univ_seance");
        jdbc.update("DELETE FROM univ_affectation");
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM enseignant WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE etablissement_id = ?", UNIVERSITE);
        for (String table : new String[]{"refresh_token", "token_reinitialisation_mot_de_passe", "univ_session"}) {
            jdbc.update("DELETE FROM " + table + " WHERE utilisateur_id IN (SELECT id FROM utilisateur WHERE role = 'PARENT' AND etablissement_id = ?)", UNIVERSITE);
        }
        jdbc.update("DELETE FROM utilisateur WHERE role = 'PARENT' AND etablissement_id = ?", UNIVERSITE);
        for (UUID compte : List.of(compteAwa, compteKeita)) {
            jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compte);
            jdbc.update("DELETE FROM utilisateur WHERE id = ?", compte);
        }
    }

    // --- Aides ---

    protected UUID ec(UUID maquette, String codeUe, String intitule, String option) {
        UUID ue = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_ue (id, etablissement_id, maquette_id, semestre, code, intitule, nature, credits, groupe_option) VALUES (?, ?, ?, 1, ?, ?, ?, 15, ?)",
                ue, UNIVERSITE, maquette, codeUe, intitule, option == null ? "FONDAMENTALE" : "OPTIONNELLE", option);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_ec (id, etablissement_id, maquette_id, ue_id, code, intitule, heures_cm, heures_td) VALUES (?, ?, ?, ?, ?, ?, 20, 8)",
                id, UNIVERSITE, maquette, ue, "EC" + codeUe, intitule);
        return id;
    }

    /** Inscrit un étudiant, en CM et en TD1. */
    protected UUID etudiant(String matricule, String nom, String prenom, UUID compte) throws Exception {
        UUID eleve = UUID.randomUUID();
        jdbc.update("INSERT INTO eleve (id, etablissement_id, utilisateur_id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, "
                + "date_inscription_initiale) VALUES (?, ?, ?, ?, ?, ?, '2004-05-06', 'F', 'ACTIF', 'VALIDE', ?)", eleve, UNIVERSITE, compte, matricule, nom, prenom, JOUR);
        UUID inscription = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_inscription (id, etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, "
                + "date_inscription, justification, montant, minimum, validee_le) VALUES (?, ?, ?, ?, ?, ?, 1, 'REPRISE', 'VALIDEE', ?, 'Reprise', 50000, 20000, now())",
                inscription, UNIVERSITE, annee, formation, maquette, eleve, JOUR);
        for (UUID g : List.of(cm, td1)) {
            appeler(scolarite, post(API + "/groupes/" + g + "/membres"), Map.of("inscriptionId", inscription)).andExpect(status().isOk());
        }
        return inscription;
    }

    /** Compte garant de l'étudiant, que celui-ci autorise à voir ces parties de son dossier. Rend le lien garant. */
    protected UUID garant(String login, UUID inscription, boolean resultats, boolean paiements, boolean absences) {
        UUID compte = UUID.randomUUID();
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, email, mot_de_passe_hash, role, statut_actif, date_creation) VALUES (?, ?, 'Diallo', 'Sekou', ?, ?, ?, 'PARENT', true, now())",
                compte, UNIVERSITE, login, login + "@test.ml", MOT_DE_PASSE);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_garant (id, etablissement_id, eleve_id, utilisateur_id, lien, resultats, paiements, absences, cree_le) "
                + "SELECT ?, ?, eleve_id, ?, 'PERE', ?, ?, ?, now() FROM univ_inscription WHERE id = ?", id, UNIVERSITE, compte, resultats, paiements, absences, inscription);
        return id;
    }

    protected UUID groupe(String type, String code, int capacite) throws Exception {
        return UUID.fromString(creer(scolarite, "/groupes", Map.of("anneeId", annee, "formationId", formation, "semestre", 1, "type", type,
                "code", code, "capacite", capacite)).get("id").asText());
    }

    protected UUID enseignant(String nom, UUID compte) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO enseignant (id, etablissement_id, utilisateur_id, matricule_enseignant, nom, prenom, statut) VALUES (?, ?, ?, ?, ?, ?, 'ACTIF')",
                id, UNIVERSITE, compte, "PL-" + nom, nom, compte == null ? "Mariam" : "Oumar");
        return id;
    }

    protected UUID salle(String nom, int capacite) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO salle (id, etablissement_id, nom, capacite) VALUES (?, ?, ?, ?)", id, UNIVERSITE, nom, capacite);
        return id;
    }

    protected ResultActions affecter(UUID enseignant, UUID... groupes) throws Exception {
        return appeler(responsable, post(PLANNING + "/affectations"), Map.of("enseignantId", enseignant, "ecId", ec, "groupeIds", List.of(groupes)));
    }

    protected Map<String, Object> seance(UUID groupe, UUID enseignant, UUID salle, LocalDate date, int debut, int fin) {
        return new HashMap<>(Map.of("anneeId", annee, "ecId", ec, "groupeIds", List.of(groupe), "enseignantId", enseignant, "salleId", salle,
                "dates", List.of(date.toString()), "heureDebut", String.format("%02d:00", debut), "heureFin", String.format("%02d:00", fin), "confirme", false));
    }

    protected ResultActions enregistrer(Map<String, Object> dto) throws Exception {
        return appeler(scolarite, post(PLANNING + "/seances"), dto);
    }

    protected JsonNode placer(Map<String, Object> dto) throws Exception {
        return creer(scolarite, "/planning/seances", dto);
    }

    protected void assertRefus(Map<String, Object> dto, String raison) throws Exception {
        assertThat(lireCorps(enregistrer(dto).andExpect(status().isConflict())).get("message").asText()).contains(raison);
    }

    protected ResultActions modifier(String id, Map<String, Object> dto, boolean suivantes) throws Exception {
        return appeler(scolarite, put(PLANNING + "/seances/" + id + "?suivantes=" + suivantes), dto);
    }

    protected ResultActions reporter(String id) throws Exception {
        return appeler(scolarite, post(PLANNING + "/seances/" + id + "/reporter"), Map.of("motif", "Enseignant malade"));
    }

    protected ResultActions declarer(String jeton, String id) throws Exception {
        return appeler(jeton, post(PLANNING + "/seances/" + id + "/faite"), Map.of("faite", true));
    }

    protected ResultActions publier() throws Exception {
        return appeler(scolarite, post(PLANNING + "/publier"), Map.of("anneeId", annee, "formationId", formation, "semestre", 1));
    }

    protected String filtre() {
        return "annee=" + annee + "&du=" + PASSE + "&au=" + LUNDI.plusWeeks(5) + "&formation=" + formation + "&semestre=1";
    }

    protected JsonNode seances() throws Exception {
        return lire(scolarite, get(PLANNING + "/seances?" + filtre())).get("seances");
    }

    protected List<String> debuts() throws Exception {
        return seances().findValuesAsText("debut").stream().filter(d -> d.contains("T")).toList();
    }

    protected JsonNode mesSeances(String jeton) throws Exception {
        return lire(jeton, get(API + "/mon-planning?du=" + PASSE + "&au=" + LUNDI.plusWeeks(5))).get("seances");
    }

    protected JsonNode lireCorps(ResultActions reponse) throws Exception {
        return objectMapper.readTree(reponse.andReturn().getResponse().getContentAsByteArray());
    }

    protected int notifications(UUID compte) {
        return jdbc.queryForObject("SELECT count(*) FROM notification_interne WHERE destinataire_utilisateur_id = ?", Integer.class, compte);
    }

    protected static JsonNode volume(JsonNode volumes, UUID groupe) {
        for (JsonNode v : volumes) {
            if (v.get("groupeId").asText().equals(groupe.toString())) {
                return v;
            }
        }
        throw new AssertionError("Volume absent");
    }
}
