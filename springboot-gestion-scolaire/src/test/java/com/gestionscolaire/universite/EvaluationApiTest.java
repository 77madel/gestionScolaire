package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Règles, épreuves, saisie, verrouillage, corrections et rattrapage (EF-EVA-01, 05 à 09, 11 et 12). */
class EvaluationApiTest extends PlanningTestBase {

    private static final String EVALUATIONS = API + "/evaluations";

    private String enseignant;
    private UUID inscriptionBah;

    @BeforeEach
    void preparerNotes() throws Exception {
        enseignant = jetonDe("keita.planning");
        inscriptionBah = etudiant("P-0002", "Bah", "Issa", null);
    }

    // --- Règles ---

    @Test
    void chaqueUniversiteRegleSesPropresCalculs() throws Exception {
        JsonNode depart = lire(direction, get(EVALUATIONS + "/reglage"));
        assertThat(depart.at("/regles/poidsControleContinu").asInt()).isEqualTo(40);
        assertThat(depart.at("/regles/compensationEntreUe").asBoolean()).isFalse();
        assertThat(exemple(reglesDeCalcul(10, 40, 60)).get("creditsAcquis").asInt()).isEqualTo(22);

        Map<String, Object> regles = reglesDeCalcul(12, 50, 50);
        regles.put("compensationEntreUe", true);
        Map<String, Object> reglage = Map.of("regles", regles, "delaiSaisieJours", 10, "saisieParPersonnel", true);
        appeler(responsable, put(EVALUATIONS + "/reglage"), reglage).andExpect(status().isForbidden());
        appeler(direction, put(EVALUATIONS + "/reglage"), reglage).andExpect(status().isOk());

        // Une nouvelle maquette reprend ces règles ; celles qui existent gardent les leurs.
        JsonNode nouvelle = creer(responsable, "/maquettes", Map.of("formationId", formation, "promotion", "2030"));
        assertThat(nouvelle.at("/regles/evaluation/poidsControleContinu").asInt()).isEqualTo(50);
        assertThat(nouvelle.at("/regles/evaluation/compensationEntreUe").asBoolean()).isTrue();
        assertThat(lire(direction, get(API + "/maquettes/" + maquette)).at("/regles/evaluation/poidsControleContinu").asInt()).isEqualTo(40);

        // Des règles qui se contredisent sont refusées.
        regles.put("noteEliminatoire", 15);
        appeler(direction, put(EVALUATIONS + "/reglage"), reglage).andExpect(status().isConflict());
        regles.put("noteEliminatoire", 25);
        appeler(direction, put(EVALUATIONS + "/reglage"), reglage).andExpect(status().isBadRequest());
    }

    @Test
    void lesReglesDUneMaquetteValideeChangentParDecisionMotivee() throws Exception {
        String chemin = API + "/maquettes/" + maquette + "/regles";
        Map<String, Object> regles = reglesDeCalcul(10, 30, 70);
        appeler(responsable, put(chemin), Map.of("promotion", "2026", "evaluation", regles)).andExpect(status().isConflict());
        appeler(responsable, post(chemin), Map.of("motif", "Conseil", "regles", regles)).andExpect(status().isForbidden());
        appeler(direction, post(chemin), Map.of("motif", " ", "regles", regles)).andExpect(status().isBadRequest());
        appeler(direction, post(chemin), Map.of("motif", "Décision du conseil du 3 mars", "regles", regles)).andExpect(status().isOk());
        assertThat(trace("DECISION_REGLES_EVALUATION")).contains("CC 30 %").contains("Décision du conseil du 3 mars");
        regles.put("creditsParSemestre", 28);
        appeler(direction, post(chemin), Map.of("motif", "Conseil", "regles", regles)).andExpect(status().isConflict());
    }

    // --- Épreuves ---

    @Test
    void lesPoidsEtLesDatesDesEpreuvesSontControles() throws Exception {
        epreuve("DEVOIR", "Devoir 1", PASSE, 60).andExpect(status().isCreated());
        assertThat(message(epreuve("TP", "TP noté", PASSE, 50))).contains("Il reste 40 %");
        assertThat(message(epreuve("DEVOIR", "Devoir 2", JOUR.minusWeeks(6), 40))).contains("pendant les cours");
        epreuve("TP", "TP noté", PASSE, 40).andExpect(status().isCreated());
        assertThat(message(epreuve("EXAMEN", "Examen", PASSE, null))).contains("Indiquez le poids");
        assertThat(message(epreuve("RATTRAPAGE", "Rattrapage", PASSE, null))).contains("première session");
        appeler(scolarite, post(cours() + "/epreuves"), Map.of("type", "EXAMEN", "intitule", "Examen", "date", PASSE.toString(), "poids", 100, "bareme", 0))
                .andExpect(status().isBadRequest());
        // Un enseignant n'atteint pas un cours qui n'est pas le sien.
        UUID autre = ec(maquette, "UE2", "Réseaux", null);
        appeler(enseignant, get(EVALUATIONS + "/cours/" + annee + "/" + autre), null).andExpect(status().isNotFound());
    }

    // --- Saisie ---

    @Test
    void lesNotesSontGardeesUneParUneEtUneMauvaiseValeurNePerdPasLesAutres() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        JsonNode r = saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 12.5, 0), note(inscriptionBah, "NOTE", 21, 0));
        assertThat(r.at("/refus/0/message").asText()).isEqualTo("La note doit être entre 0 et 20.");
        assertThat(ligne(feuille(enseignant, devoir), inscriptionAwa).get("valeur").asDouble()).isEqualTo(12.5);
        assertThat(ligne(feuille(enseignant, devoir), inscriptionBah).get("etat").isNull()).isTrue();
        assertThat(saisir(enseignant, devoir, note(inscriptionBah, "NOTE", -1, 0)).get("refus")).hasSize(1);
        assertThat(saisir(enseignant, devoir, note(inscriptionBah, "NOTE", 10.125, 0)).get("refus")).hasSize(1);

        // Renvoyer la même saisie ne change rien ; une saisie faite sur une ancienne version est signalée.
        assertThat(saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 12.5, 0)).get("refus")).isEmpty();
        assertThat(saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 14, 1)).at("/lignes/0/version").asInt()).isEqualTo(2);
        assertThat(saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 9, 1)).at("/refus/0/message").asText()).contains("maintenant « 14 »");
        assertThat(trace("MODIFICATION_NOTE")).contains("P-0001 14");

        // Zéro, absence et case vide restent distincts (EF-EVA-06).
        saisir(enseignant, devoir, note(inscriptionBah, "ABSENT", null, 0));
        assertThat(ligne(feuille(enseignant, devoir), inscriptionBah).get("etat").asText()).isEqualTo("ABSENT");
        saisir(enseignant, devoir, note(inscriptionBah, null, null, 1));
        assertThat(ligne(feuille(enseignant, devoir), inscriptionBah).get("etat").isNull()).isTrue();
    }

    @Test
    void lUniversiteChoisitQuiSaisit() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        Map<String, Object> corps = Map.of("notes", List.of(note(inscriptionAwa, "NOTE", 12, 0)));
        assertThat(message(appeler(scolarite, put(EVALUATIONS + "/epreuves/" + devoir + "/notes"), corps))).contains("L'enseignant saisit ses notes");
        appeler(direction, put(EVALUATIONS + "/reglage"), Map.of("regles", reglesDeCalcul(10, 40, 60), "delaiSaisieJours", 15, "saisieParPersonnel", true))
                .andExpect(status().isOk());
        assertThat(saisir(scolarite, devoir, note(inscriptionAwa, "NOTE", 12, 0)).get("refus")).isEmpty();
    }

    @Test
    void unEnseignantNeVoitQueSesGroupesEtUnEtudiantAucuneNote() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        // Keita n'a plus que le TD2, où il n'y a personne.
        jdbc.update("DELETE FROM univ_affectation WHERE enseignant_id = ?", keita);
        affecter(keita, td2).andExpect(status().isNoContent());
        assertThat(feuille(enseignant, devoir).get("lignes")).isEmpty();
        assertThat(saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 12, 0)).at("/refus/0/message").asText()).contains("pas dans votre liste");

        String awa = jetonDe("awa.planning");
        appeler(awa, get(EVALUATIONS + "/epreuves/" + devoir + "/notes"), null).andExpect(status().isForbidden());
        appeler(awa, get(EVALUATIONS + "/resultats?annee=" + annee + "&formation=" + formation + "&semestre=1"), null).andExpect(status().isForbidden());
        JsonNode miennes = lire(awa, get(API + "/mes-epreuves"));
        assertThat(miennes).hasSize(1);
        assertThat(miennes.at("/0/part").asInt()).isEqualTo(40);
        assertThat(miennes.toString()).doesNotContain("valeur").doesNotContain("moyenne");
    }

    // --- Classeur ---

    @Test
    void lImportSignaleLesEcartsAvantDEnregistrer() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        byte[] modele = appeler(enseignant, get(EVALUATIONS + "/epreuves/" + devoir + "/classeur"), null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode ecarts = importer(devoir, remplir(modele, "25", "abs", "Traoré"), true);
        assertThat(ecarts.get("enregistre").asBoolean()).isFalse();
        assertThat(ecarts.get("anomalies").toString()).contains("entre 0 et 20").contains("Ce matricule est celui de Awa Diallo");

        byte[] juste = remplir(modele, "15,5", "ABS", null);
        assertThat(importer(devoir, juste, false).get("nouvelles").asInt()).isEqualTo(2);
        assertThat(feuille(enseignant, devoir).at("/lignes/0/etat").isNull()).isTrue();
        assertThat(importer(devoir, juste, true).get("enregistre").asBoolean()).isTrue();
        assertThat(ligne(feuille(enseignant, devoir), inscriptionBah).get("valeur").asDouble()).isEqualTo(15.5);
        assertThat(ligne(feuille(enseignant, devoir), inscriptionAwa).get("etat").asText()).isEqualTo("ABSENT");
        assertThat(importer(devoir, juste, true).get("identiques").asInt()).isEqualTo(2);
    }

    // --- Contrôle, correction, rattrapage ---

    @Test
    void uneNoteVerrouilleeNeChangeQueParUneCorrectionValidee() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        String examen = creerEpreuve("EXAMEN", PASSE.plusDays(1), 100);
        saisir(enseignant, devoir, note(inscriptionAwa, "NOTE", 12, 0), note(inscriptionBah, "NOTE", 6, 0));
        saisir(enseignant, examen, note(inscriptionAwa, "NOTE", 13, 0));
        assertThat(message(controle(enseignant, "transmettre", 1))).contains("1 case vide");
        saisir(enseignant, examen, note(inscriptionBah, "NOTE", 0, 0));
        controle(enseignant, "transmettre", 1).andExpect(status().isOk());

        // Transmises, les notes se rendent avec un motif ; l'enseignant ne verrouille pas lui-même.
        saisirRefus(enseignant, examen, note(inscriptionBah, "NOTE", 5, 1));
        controle(enseignant, "verrouiller", 1).andExpect(status().isForbidden());
        controle(responsable, "renvoyer", 1).andExpect(status().isConflict());
        appeler(responsable, post(cours() + "/renvoyer"), Map.of("session", 1, "motif", "Vérifier le zéro")).andExpect(status().isOk());
        assertThat(notifications(compteKeita)).isEqualTo(1);
        controle(enseignant, "transmettre", 1).andExpect(status().isOk());
        controle(responsable, "verrouiller", 1).andExpect(status().isOk());

        // SR-09 : la tentative est refusée et tracée.
        assertThat(saisirRefus(enseignant, examen, note(inscriptionBah, "NOTE", 5, 1))).contains("demandez une correction");
        assertThat(trace("REFUS_MODIFICATION_NOTE")).contains("verrouille");
        assertThat(message(appeler(responsable, post(cours() + "/renvoyer"), Map.of("session", 1, "motif", "Erreur")))).contains("réservé à la direction");

        Map<String, Object> demande = Map.of("inscriptionId", inscriptionBah, "etat", "NOTE", "valeur", 8, "motif", "Page 3 non corrigée");
        String id = creer(enseignant, "/evaluations/epreuves/" + examen + "/corrections", demande).get("id").asText();
        appeler(enseignant, post(EVALUATIONS + "/epreuves/" + examen + "/corrections"), demande).andExpect(status().isConflict());
        appeler(enseignant, post(EVALUATIONS + "/corrections/" + id + "/decision"), Map.of("acceptee", true)).andExpect(status().isForbidden());
        appeler(responsable, post(EVALUATIONS + "/corrections/" + id + "/decision"), Map.of("acceptee", false)).andExpect(status().isConflict());
        appeler(responsable, post(EVALUATIONS + "/corrections/" + id + "/decision"), Map.of("acceptee", true)).andExpect(status().isOk());
        assertThat(ligne(feuille(enseignant, examen), inscriptionBah).get("valeur").asDouble()).isEqualTo(8);
        JsonNode gardee = lire(direction, get(EVALUATIONS + "/corrections")).get(0);
        assertThat(gardee.get("ancienneValeur").asDouble()).isZero();
        assertThat(gardee.get("nouvelleValeur").asDouble()).isEqualTo(8);
        assertThat(gardee.get("motif").asText()).isEqualTo("Page 3 non corrigée");
        assertThat(gardee.get("decideePar").asText()).isNotBlank();
    }

    @Test
    void personneNeDecideSaPropreCorrection() throws Exception {
        String examen = preparerSession("12", "4");
        String id = creer(direction, "/evaluations/epreuves/" + examen + "/corrections",
                Map.of("inscriptionId", inscriptionBah, "etat", "NOTE", "valeur", 20, "motif", "Erreur")).get("id").asText();
        assertThat(message(appeler(direction, post(EVALUATIONS + "/corrections/" + id + "/decision"), Map.of("acceptee", true)))).contains("elle-même");
    }

    @Test
    void leRattrapageNeContientQueCeuxQuiRepassent() throws Exception {
        preparerSession("12", "4");
        JsonNode detail = lire(enseignant, get(cours()));
        assertThat(detail.get("aRattraper").asInt()).isEqualTo(1);
        JsonNode resultats = resultats();
        assertThat(resultats.get("ecsNonVerrouilles")).isEmpty();
        assertThat(resultats.at("/etudiants/0/nom").asText()).isEqualTo("Bah");
        assertThat(resultats.at("/etudiants/0/session1/creditsAcquis").asInt()).isZero();
        assertThat(resultats.at("/etudiants/1/session1/creditsAcquis").asInt()).isEqualTo(15);

        String rattrapage = creerEpreuve("RATTRAPAGE", PASSE.plusDays(3), null);
        assertThat(feuille(enseignant, rattrapage).get("lignes")).hasSize(1);
        assertThat(message(appeler(direction, post(cours() + "/renvoyer"), Map.of("session", 1, "motif", "Erreur")))).contains("rattrapage");
        assertThat(message(controle(enseignant, "transmettre", 2))).contains("1 case vide");
        saisir(enseignant, rattrapage, note(inscriptionBah, "NOTE", 16, 0));
        controle(enseignant, "transmettre", 2).andExpect(status().isOk());
        controle(responsable, "verrouiller", 2).andExpect(status().isOk());
        // Contrôle continu 4 à 40 %, rattrapage 16 à 60 % : 11,2.
        JsonNode bah = resultats().at("/etudiants/0/session2");
        assertThat(bah.get("moyenne").asDouble()).isEqualTo(11.2);
        assertThat(bah.get("creditsAcquis").asInt()).isEqualTo(15);
        appeler(scolarite, get(EVALUATIONS + "/rattrapage?annee=" + annee + "&formation=" + formation + "&semestre=1"), null).andExpect(status().isOk());
    }

    @Test
    void uneAbsenceJustifieeOuvreUnRemplacement() throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        saisir(enseignant, devoir, note(inscriptionAwa, "ABSENT_JUSTIFIE", null, 0), note(inscriptionBah, "NOTE", 10, 0));
        Map<String, Object> dto = new HashMap<>(Map.of("type", "REMPLACEMENT", "intitule", "Remplacement", "date", PASSE.plusDays(4).toString(), "bareme", 10,
                "remplaceId", devoir));
        appeler(enseignant, post(cours() + "/epreuves"), dto).andExpect(status().isCreated());
        appeler(enseignant, post(cours() + "/epreuves"), dto).andExpect(status().isConflict());
        String remplacement = idEpreuve("REMPLACEMENT");
        assertThat(feuille(enseignant, remplacement).get("lignes")).hasSize(1);
        assertThat(lire(jetonDe("awa.planning"), get(API + "/mes-epreuves"))).hasSize(2);
        saisir(enseignant, remplacement, note(inscriptionAwa, "NOTE", 8, 0));
        String examen = creerEpreuve("EXAMEN", PASSE.plusDays(1), 100);
        saisir(enseignant, examen, note(inscriptionAwa, "NOTE", 10, 0), note(inscriptionBah, "NOTE", 10, 0));
        // 8 sur 10 vaut 16 : 16 x 40 % + 10 x 60 % = 12,4.
        assertThat(resultats().at("/etudiants/1/session1/moyenne").asDouble()).isEqualTo(12.4);
        appeler(enseignant, delete(EVALUATIONS + "/epreuves/" + devoir), null).andExpect(status().isConflict());
    }

    @Test
    void laScolariteVoitLesNotesEnRetard() throws Exception {
        jdbc.update("UPDATE univ_periode SET debut = ? WHERE annee_id = ?", JOUR.minusDays(50), annee);
        String avancement = EVALUATIONS + "/avancement?annee=" + annee + "&formation=" + formation + "&semestre=1";
        epreuve("DEVOIR", "Devoir", JOUR.minusDays(40), 100).andExpect(status().isCreated());
        JsonNode ligne = lire(scolarite, get(avancement)).get(0);
        assertThat(ligne.get("enRetard").asBoolean()).isTrue();
        assertThat(ligne.get("attendues").asInt()).isEqualTo(2);
        assertThat(ligne.get("limite").asText()).isEqualTo(JOUR.minusDays(25).toString());
        appeler(scolarite, post(cours() + "/relancer"), null).andExpect(status().isOk());
        assertThat(notifications(compteKeita)).isEqualTo(1);
        saisir(enseignant, idEpreuve("DEVOIR"), note(inscriptionAwa, "NOTE", 12, 0), note(inscriptionBah, "NON_REMISE", null, 0));
        assertThat(lire(scolarite, get(avancement)).at("/0/enRetard").asBoolean()).isFalse();
        assertThat(lire(enseignant, get(EVALUATIONS + "/mes-cours")).at("/0/remplies").asInt()).isEqualTo(2);
    }

    // --- Aides ---

    /** Un devoir et un examen de même note pour chacun, verrouillés. Rend l'examen. */
    private String preparerSession(String awa, String bah) throws Exception {
        String devoir = creerEpreuve("DEVOIR", PASSE, 100);
        String examen = creerEpreuve("EXAMEN", PASSE.plusDays(1), 100);
        for (String e : List.of(devoir, examen)) {
            saisir(enseignant, e, note(inscriptionAwa, "NOTE", awa, 0), note(inscriptionBah, "NOTE", bah, 0));
        }
        controle(responsable, "verrouiller", 1).andExpect(status().isOk());
        return examen;
    }

    private String cours() {
        return EVALUATIONS + "/cours/" + annee + "/" + ec;
    }

    private JsonNode exemple(Map<String, Object> regles) throws Exception {
        return lireCorps(appeler(direction, post(EVALUATIONS + "/reglage/exemple"), regles).andExpect(status().isOk()));
    }

    private ResultActions epreuve(String type, String intitule, LocalDate date, Integer poids) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("type", type, "intitule", intitule, "date", date.toString(), "bareme", 20));
        dto.put("poids", poids);
        return appeler(enseignant, post(cours() + "/epreuves"), dto);
    }

    private String creerEpreuve(String type, LocalDate date, Integer poids) throws Exception {
        epreuve(type, type, date, poids).andExpect(status().isCreated());
        return idEpreuve(type);
    }

    private String idEpreuve(String type) {
        return jdbc.queryForObject("SELECT id::text FROM univ_evaluation WHERE annee_id = ? AND type = ?", String.class, annee, type);
    }

    private static Map<String, Object> note(UUID inscription, String etat, Object valeur, int version) {
        Map<String, Object> note = new HashMap<>(Map.of("inscriptionId", inscription, "version", version));
        note.put("etat", etat);
        note.put("valeur", valeur);
        return note;
    }

    @SafeVarargs
    private JsonNode saisir(String jeton, String epreuve, Map<String, Object>... notes) throws Exception {
        return lireCorps(appeler(jeton, put(EVALUATIONS + "/epreuves/" + epreuve + "/notes"), Map.of("notes", List.of(notes))).andExpect(status().isOk()));
    }

    private String saisirRefus(String jeton, String epreuve, Map<String, Object> note) throws Exception {
        return message(appeler(jeton, put(EVALUATIONS + "/epreuves/" + epreuve + "/notes"), Map.of("notes", List.of(note))));
    }

    private JsonNode feuille(String jeton, String epreuve) throws Exception {
        return lire(jeton, get(EVALUATIONS + "/epreuves/" + epreuve + "/notes"));
    }

    private static JsonNode ligne(JsonNode feuille, UUID inscription) {
        for (JsonNode l : feuille.get("lignes")) {
            if (l.get("inscriptionId").asText().equals(inscription.toString())) {
                return l;
            }
        }
        throw new AssertionError("Étudiant absent de la feuille");
    }

    private ResultActions controle(String jeton, String action, int session) throws Exception {
        return appeler(jeton, post(cours() + "/" + action), Map.of("session", session));
    }

    private JsonNode resultats() throws Exception {
        return lire(responsable, get(EVALUATIONS + "/resultats?annee=" + annee + "&formation=" + formation + "&semestre=1"));
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private String trace(String action) {
        return jdbc.queryForObject("SELECT nouvelle_valeur FROM journal_audit WHERE action = ? AND etablissement_id = ? ORDER BY date_action DESC LIMIT 1",
                String.class, action, UNIVERSITE);
    }

    private JsonNode importer(String epreuve, byte[] classeur, boolean appliquer) throws Exception {
        return objectMapper.readTree(mockMvc.perform(multipart(EVALUATIONS + "/epreuves/" + epreuve + "/import")
                        .file(new MockMultipartFile("fichier", "notes.xlsx", "application/octet-stream", classeur))
                        .param("appliquer", String.valueOf(appliquer)).header("Authorization", enseignant))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    /** Remplit le modèle : Bah puis Diallo ; nom remplace celui de Diallo. */
    private static byte[] remplir(byte[] modele, String bah, String diallo, String nom) throws Exception {
        try (XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(modele)); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            var feuille = classeur.getSheetAt(0);
            feuille.getRow(1).getCell(3).setCellValue(bah);
            feuille.getRow(2).getCell(3).setCellValue(diallo);
            if (nom != null) {
                feuille.getRow(2).getCell(1).setCellValue(nom);
            }
            classeur.write(sortie);
            return sortie.toByteArray();
        }
    }
}
