package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Appel, assiduité et justificatifs (EF-PRE-01 à 08). */
@Tag("universite")
class PresenceApiTest extends PlanningTestBase {

    private static final String PRESENCES = API + "/presences";
    private static final LocalDate HIER = JOUR.minusDays(1);
    private static final MockMultipartFile CERTIFICAT = new MockMultipartFile("fichier", "certificat.pdf", "application/pdf", "%PDF-1.4 test".getBytes());

    private UUID inscriptionBakary;
    private String professeur;

    /** Awa et Bakary suivent le CM de Keita et le TD1 de Diarra. L'appel reste ouvert trois jours. */
    @BeforeEach
    void preparerAppel() throws Exception {
        inscriptionBakary = etudiant("P-0002", "Cissé", "Bakary", null);
        professeur = jetonDe("keita.planning");
        regler(72, null, null).andExpect(status().isOk());
    }

    @AfterEach
    void retirerReglage() {
        jdbc.update("DELETE FROM univ_reglage_presence WHERE etablissement_id = ?", UNIVERSITE);
    }

    @Test
    void lEnseignantFaitLAppelDeSesSeancesSeulement() throws Exception {
        UUID sienne = seancePubliee(cm, keita, grande, HIER, 8);
        UUID autre = seancePubliee(td1, diarra, petite, HIER, 10);
        assertThat(lire(professeur, get(PRESENCES + "/seances?jour=" + HIER))).hasSize(1);
        assertThat(lire(scolarite, get(PRESENCES + "/seances?jour=" + HIER))).hasSize(2);
        appeler(professeur, get(PRESENCES + "/seances/" + autre), null).andExpect(status().isNotFound());
        appel(professeur, autre, 0, Map.of(inscriptionAwa, "ABSENT")).andExpect(status().isNotFound());

        JsonNode feuille = feuille(sienne);
        assertThat(feuille.get("lignes").findValuesAsText("nom")).containsExactly("Cissé", "Diallo");
        assertThat(feuille.at("/lignes/0/statut").isNull()).isTrue();
        // Suspendu, un étudiant disparaît de la liste (RG-INS-05).
        jdbc.update("INSERT INTO univ_depart (etablissement_id, eleve_id, type, date_effet, retour_prevu, decision, saisi_le, compte_ferme) "
                + "SELECT ?, eleve_id, 'SUSPENSION', ?, ?, 'Lettre', now(), false FROM univ_inscription WHERE id = ?", UNIVERSITE, HIER, JOUR.plusDays(30), inscriptionBakary);
        assertThat(feuille(sienne).get("lignes").findValuesAsText("nom")).containsExactly("Diallo");
        appeler(jetonDe("awa.planning"), get(PRESENCES + "/seances/" + sienne), null).andExpect(status().isForbidden());
    }

    @Test
    void uneUeNonChoisieNAppellePersonne() throws Exception {
        UUID option = ec(maquette, "UE2", "Robotique", "OPT");
        UUID seance = seancePubliee(cm, keita, grande, HIER, 8);
        jdbc.update("UPDATE univ_seance SET ec_id = ? WHERE id = ?", option, seance);
        assertThat(feuille(seance).get("lignes")).isEmpty();
        jdbc.update("INSERT INTO univ_inscription_ue (etablissement_id, inscription_id, ue_id) SELECT ?, ?, ue_id FROM univ_ec WHERE id = ?", UNIVERSITE, inscriptionAwa, option);
        assertThat(feuille(seance).get("lignes").findValuesAsText("nom")).containsExactly("Diallo");
    }

    @Test
    void unAppelRenvoyeNeCreePasDeDoublonEtNEcrasePasUneCorrection() throws Exception {
        UUID seance = seancePubliee(cm, keita, grande, HIER, 8);
        Map<UUID, String> saisie = Map.of(inscriptionAwa, "ABSENT", inscriptionBakary, "PRESENT");
        assertThat(lireCorps(appel(professeur, seance, 0, saisie).andExpect(status().isOk())).get("version").asInt()).isEqualTo(1);
        // Même envoi, dont la réponse s'était perdue.
        assertThat(lireCorps(appel(professeur, seance, 0, saisie).andExpect(status().isOk())).get("version").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_presence WHERE seance_id = ?", Integer.class, seance)).isEqualTo(2);

        String saisieBakary = feuille(seance).at("/lignes/0/saisieLe").asText();
        appel(scolarite, seance, 1, Map.of(inscriptionAwa, "RETARD")).andExpect(status().isOk());
        JsonNode corrigee = feuille(seance);
        assertThat(corrigee.at("/lignes/1/statut").asText()).isEqualTo("RETARD");
        assertThat(corrigee.at("/lignes/0/saisieLe").asText()).isEqualTo(saisieBakary);
        assertRefus(appel(professeur, seance, 1, saisie), "modifié entre-temps");
        Map<String, Object> force = corps(1, null, saisie);
        appeler(professeur, put(PRESENCES + "/seances/" + seance), Map.of("version", 1, "remplacer", true, "lignes", force.get("lignes"))).andExpect(status().isOk());
        assertThat(feuille(seance).at("/lignes/1/statut").asText()).isEqualTo("ABSENT");
    }

    @Test
    void uneSaisieTardiveExigeUnMotifEtUnAppelBloqueLaSeance() throws Exception {
        assertRefus(appel(professeur, seancePubliee(cm, keita, grande, JOUR.plusDays(1), 8), 0, Map.of(inscriptionAwa, "ABSENT")), "s'ouvre 15 minutes avant");
        UUID ancienne = seancePubliee(cm, keita, grande, PASSE, 8);
        assertRefus(appel(professeur, ancienne, 0, Map.of(inscriptionAwa, "ABSENT")), "Demandez à la scolarité");
        assertRefus(appeler(professeur, put(PRESENCES + "/seances/" + ancienne), corps(0, "Oubli", Map.of(inscriptionAwa, "ABSENT"))), "Demandez à la scolarité");
        assertRefus(appel(scolarite, ancienne, 0, Map.of(inscriptionAwa, "ABSENT")), "indiquez le motif");
        appeler(scolarite, put(PRESENCES + "/seances/" + ancienne), corps(0, "Feuille papier", Map.of(inscriptionAwa, "ABSENT"))).andExpect(status().isOk());

        assertRefus(reporter(ancienne.toString()), "L'appel de cette séance est déjà fait");
        appeler(professeur, post(PRESENCES + "/seances/" + ancienne + "/effacer"), Map.of("motif", "Erreur")).andExpect(status().isForbidden());
        appeler(scolarite, post(PRESENCES + "/seances/" + ancienne + "/effacer"), Map.of("motif", "Mauvaise séance")).andExpect(status().isNoContent());
        reporter(ancienne.toString()).andExpect(status().isOk());
    }

    @Test
    void lAppelSeFermeALaFinDuCours() throws Exception {
        regler(0, null, null).andExpect(status().isOk());
        // Un cours qui dure toute la journée est en cours.
        UUID enCours = seancePubliee(cm, keita, grande, JOUR, 8);
        jdbc.update("UPDATE univ_seance SET debut = ?, fin = ? WHERE id = ?", JOUR.atStartOfDay(), JOUR.atTime(23, 59, 59), enCours);
        appel(professeur, enCours, 0, Map.of(inscriptionAwa, "ABSENT")).andExpect(status().isOk());
        UUID terminee = seancePubliee(cm, keita, grande, HIER, 8);
        assertRefus(appel(professeur, terminee, 0, Map.of(inscriptionAwa, "PRESENT")), "L'appel est fermé");

        // Saisi pendant le cours sans connexion : accepté à son arrivée, mais pas s'il a été saisi après la fin, ni s'il arrive trop tard.
        assertRefus(envoiTardif(terminee, HIER.atTime(10, 1)), "L'appel est fermé");
        envoiTardif(terminee, HIER.atTime(9, 30)).andExpect(status().isOk());
        assertThat(feuille(terminee).at("/lignes/1/statut").asText()).isEqualTo("PRESENT");
        assertRefus(appel(professeur, terminee, 1, Map.of(inscriptionAwa, "ABSENT")), "L'appel est fermé");
        assertRefus(envoiTardif(seancePubliee(cm, keita, grande, JOUR.minusDays(3), 8), JOUR.minusDays(3).atTime(9, 30)), "L'appel est fermé");
    }

    private ResultActions envoiTardif(UUID seance, LocalDateTime saisiLe) throws Exception {
        Map<String, Object> corps = new HashMap<>(corps(0, "Appel saisi sans connexion", Map.of(inscriptionAwa, "PRESENT")));
        corps.put("saisiLe", saisiLe.toString());
        return appeler(professeur, put(PRESENCES + "/seances/" + seance), corps);
    }

    @Test
    void lesSeuilsPreviennentUneFoisEtLeJustificatifCompte() throws Exception {
        regler(72, 14, 7).andExpect(status().isConflict());
        regler(72, 7, null).andExpect(status().isConflict());
        appeler(scolarite, put(PRESENCES + "/reglage"), Map.of("delaiHeures", 24)).andExpect(status().isForbidden());
        regler(720, 7, 14).andExpect(status().isOk());
        // 28 h prévues : chaque absence de 2 h en représente 7 %.
        for (int i = 3; i >= 1; i--) {
            appel(professeur, seancePubliee(cm, keita, grande, JOUR.minusDays(i), 8), 0, Map.of(inscriptionAwa, "ABSENT", inscriptionBakary, "PRESENT")).andExpect(status().isOk());
            assertThat(notifications(compteAwa)).isEqualTo(Math.min(4 - i, 2));
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_interne n JOIN utilisateur u ON u.id = n.destinataire_utilisateur_id "
                + "WHERE u.role = 'RESPONSABLE_PEDAGOGIQUE' AND n.etablissement_id = ?", Integer.class, UNIVERSITE)).isEqualTo(2);
        JsonNode awa = assiduite();
        assertThat(awa.get("nom").asText()).isEqualTo("Diallo");
        assertThat(awa.get("niveau").asText()).isEqualTo("EXCLUSION");
        assertThat(awa.at("/total/nonJustifiees").asDouble()).isEqualTo(6);
        assertThat(awa.at("/total/taux").asInt()).isZero();

        String etudiante = jetonDe("awa.planning");
        deposer(etudiante, JOUR.plusDays(1), JOUR.plusDays(1), CERTIFICAT).andExpect(status().isConflict());
        deposer(etudiante, HIER, HIER, null).andExpect(status().isConflict());
        String id = lireCorps(deposer(etudiante, JOUR.minusDays(2), HIER, CERTIFICAT).andExpect(status().isCreated())).get("id").asText();
        assertThat(lire(scolarite, get(PRESENCES + "/justificatifs")).at("/0/seances").asInt()).isEqualTo(2);
        assertThat(assiduite().at("/total/justifiees").asDouble()).isZero();
        decider(etudiante, id, true, null).andExpect(status().isForbidden());
        decider(scolarite, id, false, null).andExpect(status().isConflict());
        decider(scolarite, id, true, null).andExpect(status().isOk());

        assertThat(assiduite().at("/total/justifiees").asDouble()).isEqualTo(4);
        assertThat(assiduite().at("/total/nonJustifiees").asDouble()).isEqualTo(2);
        assertThat(assiduite().get("niveau").asText()).isEqualTo("ALERTE");
        JsonNode miennes = lire(etudiante, get(API + "/mes-absences"));
        assertThat(miennes.get("absences")).hasSize(3);
        assertThat(miennes.at("/absences/0/justifiee").asBoolean()).isTrue();
        assertThat(miennes.at("/justificatifs/0/statut").asText()).isEqualTo("ACCEPTE");
        appeler(etudiante, get(API + "/mes-absences/justificatifs/" + id + "/fichier"), null).andExpect(status().isOk());
        appeler(professeur, get(PRESENCES + "/justificatifs/" + id + "/fichier"), null).andExpect(status().isForbidden());
        // Revenir sur une décision demande un motif.
        decider(scolarite, id, false, null).andExpect(status().isConflict());
        decider(scolarite, id, false, "Certificat non signé").andExpect(status().isOk());
        assertThat(assiduite().at("/total/justifiees").asDouble()).isZero();
    }

    @Test
    void uneDispenseNeCompteNiPresenceNiAbsence() throws Exception {
        appel(professeur, seancePubliee(cm, keita, grande, HIER, 8), 0, Map.of(inscriptionAwa, "DISPENSE", inscriptionBakary, "RETARD")).andExpect(status().isOk());
        JsonNode etudiants = lire(scolarite, get(PRESENCES + "/assiduite?annee=" + annee + "&formation=" + formation + "&semestre=1")).get("etudiants");
        assertThat(etudiants.at("/1/total/taux").isNull()).isTrue();
        assertThat(etudiants.at("/0/total/taux").asInt()).isEqualTo(100);
        assertThat(etudiants.at("/0/total/retards").asInt()).isEqualTo(1);
    }

    @Test
    void laFeuilleDEmargementListeLesEtudiants() throws Exception {
        // TD1 a 30 places.
        for (int i = 10; i < 38; i++) {
            etudiant("P-00" + i, "Traoré", "Étudiant " + i, null);
        }
        byte[] pdf = appeler(professeur, get(PRESENCES + "/seances/" + seancePubliee(cm, keita, grande, JOUR.plusDays(1), 8) + "/emargement"), null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = PDDocument.load(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(2);
            assertThat(new PDFTextStripper().getText(document)).contains("Feuille d'émargement : Algorithmique", "P-0001", "Diallo Awa", "Étudiant 37", "Signature de l'enseignant");
        }
    }

    // --- Aides ---

    /** Séance de deux heures, déjà publiée. */
    private UUID seancePubliee(UUID groupe, UUID enseignant, UUID salle, LocalDate date, int heure) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_seance (id, etablissement_id, annee_id, ec_id, enseignant_id, salle_id, type, debut, fin, publiee) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, true)",
                id, UNIVERSITE, annee, ec, enseignant, salle, groupe.equals(cm) ? "CM" : "TD", date.atTime(heure, 0), date.atTime(heure + 2, 0));
        jdbc.update("INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, debut, fin, occupe) VALUES (?, ?, ?, ?, ?, true)",
                UNIVERSITE, id, groupe, date.atTime(heure, 0), date.atTime(heure + 2, 0));
        return id;
    }

    private JsonNode feuille(UUID seance) throws Exception {
        return lire(scolarite, get(PRESENCES + "/seances/" + seance));
    }

    private static Map<String, Object> corps(int version, String motif, Map<UUID, String> valeurs) {
        List<Map<String, Object>> lignes = valeurs.entrySet().stream().map(v -> Map.<String, Object>of("inscriptionId", v.getKey(), "statut", v.getValue())).toList();
        return motif == null ? Map.of("version", version, "lignes", lignes) : Map.of("version", version, "motif", motif, "lignes", lignes);
    }

    private ResultActions appel(String jeton, UUID seance, int version, Map<UUID, String> valeurs) throws Exception {
        return appeler(jeton, put(PRESENCES + "/seances/" + seance), corps(version, null, valeurs));
    }

    private void assertRefus(ResultActions reponse, String raison) throws Exception {
        assertThat(lireCorps(reponse.andExpect(status().isConflict())).get("message").asText()).contains(raison);
    }

    private ResultActions regler(int delai, Integer alerte, Integer exclusion) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("delaiHeures", delai));
        dto.put("seuilAlerte", alerte);
        dto.put("seuilExclusion", exclusion);
        return appeler(direction, put(PRESENCES + "/reglage"), dto);
    }

    /** Premier étudiant du bilan : le plus proche de l'exclusion. */
    private JsonNode assiduite() throws Exception {
        return lire(scolarite, get(PRESENCES + "/assiduite?annee=" + annee + "&formation=" + formation + "&semestre=1")).at("/etudiants/0");
    }

    private ResultActions deposer(String jeton, LocalDate debut, LocalDate fin, MockMultipartFile fichier) throws Exception {
        var requete = multipart(API + "/mes-absences/justificatifs");
        if (fichier != null) {
            requete.file(fichier);
        }
        return appeler(jeton, requete.param("debut", debut.toString()).param("fin", fin.toString()).param("motif", "Maladie"), null);
    }

    private ResultActions decider(String jeton, String id, boolean accepte, String motif) throws Exception {
        return appeler(jeton, post(PRESENCES + "/justificatifs/" + id + "/decision"), motif == null ? Map.of("accepte", accepte) : Map.of("accepte", accepte, "motif", motif));
    }
}
