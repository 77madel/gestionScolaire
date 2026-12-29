package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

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

/** Salles, surveillants, convocations et copies anonymes (EF-EVA-02 à 04). */
class ExamenApiTest extends PlanningTestBase {

    private static final String EXAMENS = API + "/examens";
    private static final LocalDate PROCHAIN = LUNDI.plusWeeks(1);

    private String enseignant;
    private UUID inscriptionBah;

    @BeforeEach
    void preparerExamens() throws Exception {
        enseignant = jetonDe("keita.planning");
        inscriptionBah = etudiant("P-0002", "Bah", "Issa", null);
    }

    @Test
    void lEtudiantConvoqueVoitSonHeureSaSalleEtSaPlace() throws Exception {
        String examen = epreuve(ec, "EXAMEN", PROCHAIN);
        String awa = jetonDe("awa.planning");
        JsonNode r = organiser(examen, PROCHAIN, 8, 10, true, salle(petite, 1), salle(grande, 100, keita));
        assertThat(r.at("/organisation/salles").findValuesAsText("occupees")).containsExactlyInAnyOrder("1", "1");
        assertThat(r.get("manques").toString()).contains("Pas de surveillant : salle S12");
        assertThat(message(appeler(scolarite, post(EXAMENS + "/" + examen + "/publier"), null))).contains("Pas de surveillant");
        assertThat(lire(awa, get(API + "/mes-epreuves")).at("/0/salle").isNull()).isTrue();
        assertThat(lire(enseignant, get(API + "/mes-surveillances"))).isEmpty();
        appeler(enseignant, get(EXAMENS + "/" + examen + "/emargement?salle=" + grande), null).andExpect(status().isNotFound());

        organiser(examen, PROCHAIN, 8, 10, true, salle(petite, 1, diarra), salle(grande, 100, keita));
        appeler(scolarite, post(EXAMENS + "/" + examen + "/publier"), null).andExpect(status().isOk());
        JsonNode mienne = lire(awa, get(API + "/mes-epreuves")).get(0);
        // Bah est la première par ordre alphabétique : Awa passe dans la salle suivante.
        assertThat(mienne.get("salle").asText()).isEqualTo("Amphi");
        assertThat(mienne.get("place").asInt()).isEqualTo(1);
        assertThat(mienne.toString()).doesNotContain("copie");
        assertThat(notifications(compteAwa)).isEqualTo(1);
        assertThat(notifications(compteKeita)).isEqualTo(1);
        assertThat(pdf(awa, API + "/mes-epreuves/convocation")).contains("Diallo Awa").contains("Algorithmique").contains("Amphi").doesNotContain("Bah");
        assertThat(pdf(scolarite, EXAMENS + "/convocations?annee=" + annee + "&formation=" + formation + "&semestre=1&session=1")).contains("Diallo Awa").contains("Bah Issa");

        // Le surveillant n'a que sa salle, et jamais les numéros de copie.
        JsonNode surveillance = lire(enseignant, get(API + "/mes-surveillances")).get(0);
        assertThat(surveillance.get("salle").asText()).isEqualTo("Amphi");
        String copie = copie(examen, inscriptionAwa);
        assertThat(pdf(enseignant, EXAMENS + "/" + examen + "/emargement?salle=" + grande)).contains("Diallo Awa").doesNotContain("Bah").doesNotContain(copie);
        appeler(enseignant, get(EXAMENS + "/" + examen + "/emargement"), null).andExpect(status().isNotFound());
        appeler(enseignant, get(EXAMENS + "/" + examen + "/etiquettes"), null).andExpect(status().isForbidden());
        assertThat(pdf(scolarite, EXAMENS + "/" + examen + "/etiquettes")).contains(copie).contains("Diallo Awa");
    }

    @Test
    void uneConvocationEnvoyeeGardeLesPlacesEtPrevientSeulementCeuxQuiChangent() throws Exception {
        String examen = epreuve(ec, "EXAMEN", PROCHAIN);
        organiser(examen, PROCHAIN, 8, 10, true, salle(petite, 40, diarra));
        String copie = copie(examen, inscriptionAwa);
        appeler(scolarite, post(EXAMENS + "/" + examen + "/publier"), null).andExpect(status().isOk());
        etudiant("P-0003", "Arama", "Ali", null);
        assertThat(lireExamen(examen).get("manques").toString()).contains("1 étudiant n'a pas de place");
        organiser(examen, PROCHAIN, 8, 10, true, salle(petite, 40, diarra));
        assertThat(place(examen, inscriptionAwa)).isEqualTo(2);
        assertThat(notifications(compteAwa)).isEqualTo(1);
        organiser(examen, PROCHAIN.plusDays(1), 8, 10, true, salle(petite, 40, diarra));
        assertThat(notifications(compteAwa)).isEqualTo(2);
        assertThat(copie(examen, inscriptionAwa)).isEqualTo(copie);
        assertThat(lireExamen(examen).get("date").asText()).isEqualTo(PROCHAIN.plusDays(1).toString());

        // La date appartient maintenant à la scolarité.
        assertThat(message(appeler(enseignant, delete(API + "/evaluations/epreuves/" + examen), null))).contains("Examens");
        appeler(scolarite, delete(EXAMENS + "/" + examen), null).andExpect(status().isOk());
        assertThat(notifications(compteAwa)).isEqualTo(3);
        appeler(enseignant, delete(API + "/evaluations/epreuves/" + examen), null).andExpect(status().isOk());
    }

    @Test
    void personneNEstADeuxEndroitsEnMemeTemps() throws Exception {
        UUID reseaux = ec(maquette, "UE2", "Réseaux", null);
        String algo = epreuve(ec, "EXAMEN", PROCHAIN);
        String reseau = epreuve(reseaux, "EXAMEN", PROCHAIN);
        assertThat(refus(algo, 8, 10, salle(petite, 41, diarra))).contains("n'a que 40 places");
        assertThat(refus(algo, 8, 10, salle(petite, 1, diarra))).contains("1 places pour 2 étudiants");
        assertThat(refus(algo, 8, 10, salle(petite, 20, diarra), salle(grande, 20, diarra))).contains("surveillant est choisi deux fois");
        organiser(algo, PROCHAIN, 8, 10, false, salle(petite, 40, diarra));
        assertThat(refus(reseau, 9, 11, salle(petite, 40, keita))).contains("La salle S12 est déjà prise").contains("Algorithmique");
        assertThat(refus(reseau, 9, 11, salle(grande, 40, diarra))).contains("surveille déjà");
        assertThat(refus(reseau, 9, 11, salle(grande, 40, keita))).contains("2 étudiants passent déjà");
        organiser(reseau, PROCHAIN, 10, 12, false, salle(petite, 40, diarra));

        // Le planning des cours et celui des examens se voient.
        assertRefus(seance(cm, keita, petite, PROCHAIN, 9, 11), "examen occupe la salle S12");
        assertRefus(seance(cm, diarra, grande, PROCHAIN, 9, 11), "");
        placer(seance(cm, keita, grande, PROCHAIN, 14, 16));
        assertThat(refus(algo, 15, 17, salle(grande, 40, diarra))).contains("la salle Amphi a déjà");
        assertThat(refus(algo, 15, 17, salle(petite, 40, keita))).contains("Oumar Keita a déjà");
        jdbc.update("INSERT INTO univ_indisponibilite (etablissement_id, enseignant_id, debut, fin, motif) VALUES (?, ?, ?, ?, 'Mission')",
                UNIVERSITE, diarra, PROCHAIN.atTime(8, 0), PROCHAIN.atTime(12, 0));
        assertThat(refus(algo, 8, 10, salle(petite, 40, diarra))).contains("Mariam Diarra est indisponible");
    }

    @Test
    void leCorrecteurNeVoitQueDesNumerosDeCopieJusquAuVerrouillage() throws Exception {
        LocalDate jour = PASSE.plusDays(1);
        String examen = epreuve(ec, "EXAMEN", jour);
        String devoir = epreuve(ec, "DEVOIR", jour);
        saisir(devoir, note(inscriptionAwa.toString(), 12, 0), note(inscriptionBah.toString(), 12, 0));
        organiser(examen, jour, 8, 10, true, salle(petite, 40, diarra));
        String copieAwa = copie(examen, inscriptionAwa);
        JsonNode feuille = feuille(examen);
        assertThat(feuille.get("anonyme").asBoolean()).isTrue();
        assertThat(feuille.get("lignes").toString()).contains(copieAwa).doesNotContain("Diallo").doesNotContain("P-0001").doesNotContain(inscriptionAwa.toString()).doesNotContain("TD1");
        assertThat(saisir(examen, note(inscriptionAwa.toString(), 15, 0)).get("refus")).hasSize(1);

        String refAwa = reference(feuille, copieAwa);
        String refBah = reference(feuille, copie(examen, inscriptionBah));
        JsonNode r = saisir(examen, note(refAwa, 15, 0), note(refBah, 25, 0));
        assertThat(r.at("/lignes/0/valeur").asDouble() + r.at("/lignes/1/valeur").asDouble()).isEqualTo(15);
        assertThat(r.at("/refus/0/inscriptionId").asText()).isEqualTo(refBah);
        saisir(examen, note(refBah, null, 0));
        // Même la page des moyennes ne trahit pas la copie.
        assertThat(resultats().toString()).doesNotContain("13.8");
        assertThat(message(organisation(examen, jour, 9, 11, true, salle(petite, 40, diarra)))).contains("Des notes sont déjà saisies");
        assertThat(message(appeler(scolarite, delete(EXAMENS + "/" + examen), null))).contains("Des notes sont déjà saisies");

        // Un étudiant inscrit après n'a pas de copie : la transmission l'attend.
        UUID ali = etudiant("P-0003", "Arama", "Ali", null);
        saisir(devoir, note(ali.toString(), 8, 0));
        assertThat(message(controle("verrouiller"))).contains("sans numéro de copie");
        organiser(examen, jour, 8, 10, true, salle(petite, 40, diarra));
        assertThat(place(examen, inscriptionAwa)).isEqualTo(2);
        assertThat(copie(examen, inscriptionAwa)).isEqualTo(copieAwa);
        saisir(examen, note(reference(feuille(examen), copie(examen, ali)), 10, 0));

        // Bah avait un justificatif : l'absence devient justifiée quand les noms reviennent.
        jdbc.update("INSERT INTO univ_justificatif (etablissement_id, eleve_id, debut, fin, motif, statut, depose_le) SELECT ?, eleve_id, ?, ?, 'Maladie', 'ACCEPTE', now() FROM univ_inscription WHERE id = ?",
                UNIVERSITE, jour, jour, inscriptionBah);
        controle("verrouiller").andExpect(status().isOk());
        JsonNode levee = feuille(examen);
        assertThat(levee.get("anonyme").asBoolean()).isFalse();
        assertThat(levee.get("lignes").toString()).contains("Diallo").contains("ABSENT_JUSTIFIE");
        assertThat(resultats().toString()).contains("13.8");
    }

    @Test
    void deuxCorrecteursNotentSansSeVoirPuisHarmonisent() throws Exception {
        LocalDate jour = PASSE.plusDays(1);
        String examen = epreuve(ec, "EXAMEN", jour);
        String devoir = epreuve(ec, "DEVOIR", jour);
        saisir(devoir, note(inscriptionAwa.toString(), 12, 0), note(inscriptionBah.toString(), 12, 0));
        organiser(examen, jour, 8, 10, true, salle(petite, 40, diarra));
        UUID sow = enseignant("Sow", compte("sow.planning"));
        String second = jetonDe("sow.planning");
        String chemin = API + "/evaluations/epreuves/" + examen;
        String sien = API + "/evaluations/mes-secondes-corrections";

        appeler(second, get(sien + "/" + examen), null).andExpect(status().isNotFound());
        appeler(enseignant, put(chemin + "/double-correction"), Map.of("correcteurId", sow)).andExpect(status().isForbidden());
        appeler(scolarite, put(chemin + "/double-correction"), Map.of("correcteurId", sow)).andExpect(status().isOk());
        assertThat(lire(second, get(sien)).at("/0/copies").asInt()).isEqualTo(2);
        appeler(enseignant, get(sien + "/" + examen), null).andExpect(status().isNotFound());
        appeler(second, get(chemin + "/notes"), null).andExpect(status().isNotFound());

        String awa = copie(examen, inscriptionAwa);
        String refAwa = reference(feuille(examen), awa);
        String refBah = reference(feuille(examen), copie(examen, inscriptionBah));
        saisir(examen, note(refAwa, 10, 0));
        // Le second correcteur ne lit ni les noms, ni la première note ; le premier attend d'avoir écrit la sienne.
        JsonNode vues = lire(second, get(sien + "/" + examen)).get("copies");
        assertThat(vues.toString()).contains(awa).doesNotContain("Diallo").doesNotContain("10.0");
        // Aucun champ ne vaut la première note. Un « 10 » dans une référence tirée au hasard n'en est pas une.
        assertThat(vues).allSatisfy(copie -> assertThat(copie).noneMatch(valeur -> valeur.isNumber() || "10".equals(valeur.asText())));
        assertThat(message(noterSecond(second, examen, refAwa, 25))).contains("entre 0 et 20");
        noterSecond(second, examen, refAwa, 15).andExpect(status().isOk());
        noterSecond(second, examen, refBah, 7).andExpect(status().isOk());
        JsonNode bah = copieDouble(chemin, refBah);
        assertThat(bah.get("seconde").isNull()).isTrue();
        assertThat(bah.get("manque").asText()).contains("première note");
        JsonNode a = copieDouble(chemin, refAwa);
        assertThat(a.get("ecart").asDouble()).isEqualTo(5);
        assertThat(a.get("ecartFort").asBoolean()).isTrue();
        assertThat(a.get("moyenne").asDouble()).isEqualTo(12.5);

        saisir(examen, note(refBah, 8, 0));
        assertThat(copieDouble(chemin, refBah).get("ecartFort").asBoolean()).isFalse();
        assertThat(message(controle("verrouiller"))).contains("double correction à finir pour 2");
        assertThat(message(appeler(scolarite, put(chemin + "/double-correction"), Map.of("correcteurId", diarra)))).contains("déjà saisi");
        appeler(second, post(chemin + "/harmonisation"), harmonisation(refAwa, 13)).andExpect(status().isNotFound());
        appeler(enseignant, post(chemin + "/harmonisation"), harmonisation(refAwa, 13)).andExpect(status().isOk());
        appeler(enseignant, post(chemin + "/harmonisation"), harmonisation(refBah, 7.5)).andExpect(status().isOk());
        a = copieDouble(chemin, refAwa);
        assertThat(a.get("premiere").asDouble()).isEqualTo(10);
        assertThat(a.get("finale").asDouble()).isEqualTo(13);
        assertThat(message(noterSecond(second, examen, refAwa, 16))).contains("déjà harmonisée");
        // Une note reprise après coup demande une nouvelle harmonisation.
        saisir(examen, note(refAwa, 14, 2));
        assertThat(message(controle("verrouiller"))).contains("double correction à finir pour 1");
        appeler(enseignant, post(chemin + "/harmonisation"), harmonisation(refAwa, 14.5)).andExpect(status().isOk());
        controle("verrouiller").andExpect(status().isOk());
        assertThat(jdbc.queryForList("SELECT valeur FROM univ_note WHERE evaluation_id = ?::uuid ORDER BY valeur", java.math.BigDecimal.class, examen).toString()).isEqualTo("[7.50, 14.50]");
        assertThat(message(noterSecond(second, examen, refAwa, 16))).contains("transmises");
    }

    // --- Aides ---

    private UUID compte(String identifiant) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) SELECT ?, etablissement_id, 'Sow', 'Test', ?, mot_de_passe_hash, role, true, now() FROM utilisateur WHERE id = ?",
                id, identifiant, compteKeita);
        return id;
    }

    private static Map<String, Object> harmonisation(String reference, double valeur) {
        return Map.of("notes", List.of(Map.of("reference", reference, "valeur", valeur)));
    }

    private ResultActions noterSecond(String jeton, String examen, String reference, double valeur) throws Exception {
        return appeler(jeton, put(API + "/evaluations/mes-secondes-corrections/" + examen), harmonisation(reference, valeur));
    }

    private JsonNode copieDouble(String chemin, String reference) throws Exception {
        for (JsonNode c : lire(enseignant, get(chemin + "/double-correction")).get("copies")) {
            if (c.get("reference").asText().equals(reference)) {
                return c;
            }
        }
        throw new AssertionError("Copie absente");
    }


    private String epreuve(UUID cours, String type, LocalDate date) throws Exception {
        String chemin = API + "/evaluations/cours/" + annee + "/" + cours + "/epreuves";
        appeler(responsable, post(chemin), Map.of("type", type, "intitule", type, "date", date.toString(), "bareme", 20, "poids", 100)).andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id::text FROM univ_evaluation WHERE annee_id = ? AND type = ? ORDER BY ec_id = ? DESC LIMIT 1", String.class, annee, type, cours);
    }

    private static Map<String, Object> salle(UUID id, int places, UUID... surveillants) {
        return Map.of("salleId", id, "places", places, "surveillants", List.of(surveillants));
    }

    @SafeVarargs
    private ResultActions organisation(String examen, LocalDate jour, int debut, int fin, boolean anonyme, Map<String, Object>... salles) throws Exception {
        return appeler(scolarite, put(EXAMENS + "/" + examen), Map.of("debut", jour.atTime(debut, 0).toString(), "fin", jour.atTime(fin, 0).toString(),
                "anonyme", anonyme, "salles", List.of(salles)));
    }

    @SafeVarargs
    private JsonNode organiser(String examen, LocalDate jour, int debut, int fin, boolean anonyme, Map<String, Object>... salles) throws Exception {
        return lireCorps(organisation(examen, jour, debut, fin, anonyme, salles).andExpect(status().isOk()));
    }

    @SafeVarargs
    private String refus(String examen, int debut, int fin, Map<String, Object>... salles) throws Exception {
        return message(organisation(examen, PROCHAIN, debut, fin, false, salles));
    }

    private JsonNode lireExamen(String id) throws Exception {
        for (JsonNode e : lire(scolarite, get(EXAMENS + "?annee=" + annee + "&formation=" + formation + "&semestre=1")).get("examens")) {
            if (e.get("evaluationId").asText().equals(id)) {
                return e;
            }
        }
        throw new AssertionError("Examen absent");
    }

    private String copie(String examen, UUID inscription) {
        return jdbc.queryForObject("SELECT copie FROM univ_examen_place WHERE evaluation_id = ?::uuid AND inscription_id = ?", String.class, examen, inscription);
    }

    private int place(String examen, UUID inscription) {
        return jdbc.queryForObject("SELECT numero FROM univ_examen_place WHERE evaluation_id = ?::uuid AND inscription_id = ?", Integer.class, examen, inscription);
    }

    private JsonNode feuille(String examen) throws Exception {
        return lire(enseignant, get(API + "/evaluations/epreuves/" + examen + "/notes"));
    }

    private static String reference(JsonNode feuille, String copie) {
        for (JsonNode l : feuille.get("lignes")) {
            if (l.get("matricule").asText().equals(copie)) {
                return l.get("inscriptionId").asText();
            }
        }
        throw new AssertionError("Copie absente");
    }

    /** Sans valeur : absent. */
    private static Map<String, Object> note(String reference, Integer valeur, int version) {
        Map<String, Object> note = new HashMap<>(Map.of("inscriptionId", reference, "version", version, "etat", valeur == null ? "ABSENT" : "NOTE"));
        note.put("valeur", valeur);
        return note;
    }

    @SafeVarargs
    private JsonNode saisir(String epreuve, Map<String, Object>... notes) throws Exception {
        return lireCorps(appeler(enseignant, put(API + "/evaluations/epreuves/" + epreuve + "/notes"), Map.of("notes", List.of(notes))).andExpect(status().isOk()));
    }

    private ResultActions controle(String action) throws Exception {
        return appeler(responsable, post(API + "/evaluations/cours/" + annee + "/" + ec + "/" + action), Map.of("session", 1));
    }

    private JsonNode resultats() throws Exception {
        return lire(responsable, get(API + "/evaluations/resultats?annee=" + annee + "&formation=" + formation + "&semestre=1"));
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private String pdf(String jeton, String chemin) throws Exception {
        try (PDDocument document = PDDocument.load(appeler(jeton, get(chemin), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
