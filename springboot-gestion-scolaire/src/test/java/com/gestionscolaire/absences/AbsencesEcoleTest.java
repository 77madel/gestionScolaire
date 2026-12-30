package com.gestionscolaire.absences;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Appel, messages après délai, justificatifs, rappels et jours sans cours d'une école. */
class AbsencesEcoleTest extends EcoleNeuveTest {

    private static final LocalDate JOUR = LocalDate.now(), LUNDI = JOUR.with(TemporalAdjusters.previous(DayOfWeek.MONDAY));

    @Autowired private MessagesAbsenceService messagesAbsence;
    @Autowired private RappelsAppelService rappels;
    @Autowired private SeuilsAbsenceService seuils;

    private String a, maths, salle, moussa, sira, ali, binta, famille, surveillante, cours, edt;

    @BeforeEach
    void uneEcole() {
        a = classe("7e A", 45);
        maths = matiere("Mathématiques", 4);
        salle = salle("Salle 1", 45, null);
        moussa = enseignant("Moussa", "Diarra");
        sira = enseignant("Sira", "Coulibaly");
        affecter(moussa, a, maths, 4);
        ali = eleve(a, "Traoré", "Ali", "M");
        binta = eleve(a, "Traoré", "Binta", "F");
        famille = parent(ali, binta);
        surveillante = compte("SURVEILLANCE", "Oumou", "Keïta");
        edt = id();
        jdbc.update("INSERT INTO emploi_du_temps (id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, etablissement_id) VALUES (?::uuid, ?::uuid, 1, 'PUBLIE', ?, now(), now(), ?::uuid)", edt, annee, debutAnnee, ecole);
        cours = cours(a, "LUNDI", 8);
    }

    @Test
    void unAppelTardifSeCorrigeSansRienEcraser() throws Exception {
        JsonNode lus = corps(200, GET, "/api/appels?du=" + LUNDI + "&jours=8", loginDe(moussa), null);
        assertThat(lus.get("cours").findValuesAsText("date")).startsWith(LUNDI.toString());
        assertThat(lus.get("cours").get(0).get("appel").isNull()).isTrue();
        assertThat(lus.get("classes").get(0).get("eleves").findValuesAsText("prenom")).containsExactly("Ali", "Binta");
        assertThat(corps(200, GET, "/api/appels?du=" + LUNDI + "&enseignantId=" + moussa, loginDe(sira), null).get("cours")).isEmpty();
        texte(403, PUT, "/api/appels", loginDe(sira), appel(0, false, absent(ali)));

        JsonNode fait = corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false, absent(ali)));
        assertThat(fait.get("conflit").asBoolean()).isFalse();
        assertThat(fait.get("appel").get("version").asInt()).isEqualTo(1);
        // Le même appel renvoyé deux fois par un téléphone ne compte qu'une fois.
        assertThat(corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false, absent(ali))).get("appel").get("version").asInt()).isEqualTo(1);
        assertThat(absences()).isEqualTo(1);

        JsonNode corrige = corps(200, PUT, "/api/appels", surveillante, appel(1, false, retard(ali, 10), absent(binta)));
        assertThat(corrige.get("appel").get("version").asInt()).isEqualTo(2);
        JsonNode conflit = corps(200, PUT, "/api/appels", loginDe(moussa), appel(1, false));
        assertThat(conflit.get("conflit").asBoolean()).isTrue();
        assertThat(conflit.get("appel").get("faitPar").asText()).isEqualTo("Oumou Keïta");
        assertThat(absences()).isEqualTo(2);
        assertThat(corps(200, PUT, "/api/appels", loginDe(moussa), appel(1, true)).get("appel").get("marques")).isEmpty();
        assertThat(absences()).isZero();

        assertThat(texte(409, PUT, "/api/appels", loginDe(moussa), Map.of("classeId", a, "creneauId", cours, "date", LUNDI.plusDays(14).toString(), "demiJournee", "MATIN", "marques", List.of(), "version", 0))).contains("à l'avance");
        assertThat(texte(409, PUT, "/api/appels", loginDe(moussa), Map.of("classeId", a, "creneauId", cours, "date", LUNDI.minusDays(1).toString(), "demiJournee", "MATIN", "marques", List.of(), "version", 0))).contains("n'a pas lieu");
        // Un élève d'une autre classe est ignoré.
        String autre = eleve(classe("7e B", 45), "Diallo", "Zan", "M");
        assertThat(corps(200, PUT, "/api/appels", loginDe(moussa), appel(3, false, absent(autre), absent(ali))).get("appel").get("marques")).hasSize(1);
    }

    @Test
    void uneAbsenceDUnAutreJourAttendLAccordDeLaSurveillance() throws Exception {
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false, absent(ali)));
        tache(messagesAbsence::envoyerLesMessagesDus);
        assertThat(messages(famille)).isEmpty();
        JsonNode message = corps(200, GET, "/api/suivi-absences/a-traiter", surveillante, null).get("messages").get(0);
        assertThat(message.get("contenu").asText()).startsWith("École Neuve : Ali T., classe 7e A, est absent(e) le lundi").contains("matin");
        texte(403, POST, "/api/suivi-absences/messages", loginDe(moussa), Map.of("ids", List.of(message.get("id").asText()), "envoyer", true));
        texte(204, POST, "/api/suivi-absences/messages", surveillante, Map.of("ids", List.of(message.get("id").asText()), "envoyer", true));
        texte(204, POST, "/api/suivi-absences/messages", surveillante, Map.of("ids", List.of(message.get("id").asText()), "envoyer", true));
        assertThat(messages(famille)).singleElement().asString().contains("Absence de Ali");
    }

    @Test
    void leMessageDuJourPartApresLeDelaiEtUneSeuleFois() throws Exception {
        String absence = corps(201, POST, "/api/absences", surveillante, manuelle(ali)).get("id").asText();
        corps(201, POST, "/api/absences", surveillante, manuelle(binta));
        tache(messagesAbsence::envoyerLesMessagesDus);
        assertThat(messages(famille)).isEmpty();
        // Corrigée avant la fin du délai : la famille d'Ali ne reçoit rien.
        texte(204, DELETE, "/api/absences/" + absence, surveillante, null);
        jdbc.update("UPDATE message_absence SET prevu_le = now() - interval '1 day' WHERE etablissement_id = ?::uuid", ecole);
        tache(messagesAbsence::envoyerLesMessagesDus);
        corps(201, POST, "/api/absences", surveillante, manuelle(binta));
        tache(messagesAbsence::envoyerLesMessagesDus);
        assertThat(messages(famille)).singleElement().asString().contains("Absence de Binta", "Binta T.");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM message_absence WHERE eleve_id = ?::uuid AND statut = 'ENVOYE'", Integer.class, binta)).isEqualTo(1);
    }

    @Test
    void uneEcolePeutFermerLesMessages() throws Exception {
        texte(403, GET, "/api/reglage-absences", surveillante, null);
        regler(false);
        corps(201, POST, "/api/absences", surveillante, manuelle(ali));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM message_absence WHERE etablissement_id = ?::uuid", Integer.class, ecole)).isZero();
    }

    @Test
    void laFamilleExpliqueEtLaSurveillanceDecide() throws Exception {
        cours(a, "LUNDI", 10);
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false, absent(ali)));
        String second = jdbc.queryForObject("SELECT id::text FROM creneau_edt WHERE classe_id = ?::uuid AND heure_debut = '10:00'", String.class, a);
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(second, LUNDI, 0, false, absent(ali)));
        String absence = jdbc.queryForObject("SELECT id::text FROM absence WHERE eleve_id = ?::uuid LIMIT 1", String.class, ali);
        texte(403, POST, "/api/absences/" + absence + "/justifier?typeMotif=MALADIE", loginDe(moussa), null);
        justifier(403, parent(eleve(a, "Diallo", "Zan", "M")), ali, absence);
        justifier(204, famille, ali, absence);
        // Les messages en attente n'ont plus de raison d'être : la famille a déjà répondu.
        JsonNode recu = corps(200, GET, "/api/suivi-absences/a-traiter", surveillante, null).get("justificatifs").get(0);
        assertThat(recu.get("cours").asInt()).isEqualTo(2);
        assertThat(recu.get("fichier").asBoolean()).isTrue();
        assertThat(texte(409, POST, "/api/suivi-absences/justificatifs/" + absence, surveillante, Map.of("accepte", false))).contains("pourquoi");
        texte(204, POST, "/api/suivi-absences/justificatifs/" + absence, surveillante, Map.of("accepte", true));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM absence WHERE eleve_id = ?::uuid AND statut_justification = 'JUSTIFIE' AND justifie_par_id IS NOT NULL AND type_motif = 'FAMILIAL'", Integer.class, ali)).isEqualTo(2);
        assertThat(messages(famille)).singleElement().asString().contains("Absence justifiée");
        justifier(409, famille, ali, absence);
    }

    @Test
    void unAppelOublieEstRappeleUneFoisSaufUnJourFerme() throws Exception {
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 20)));
        assertThat(messages(loginDe(moussa))).as("école qui ne fait pas encore l'appel").isEmpty();
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(cours, LUNDI.minusWeeks(1), 0, false));
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 10)));
        assertThat(messages(loginDe(moussa))).isEmpty();
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 20)));
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 25)));
        assertThat(messages(loginDe(moussa))).containsExactly("Appel à faire : 7e A, Mathématiques de 08:00.");
        assertThat(messages(surveillante)).isEmpty();
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 35)));
        tache(() -> rappels.rappeler(LUNDI.atTime(8, 40)));
        assertThat(messages(surveillante)).singleElement().asString().contains("Appel pas encore fait", "7e A");
        assertThat(messages(direction)).isEmpty();
        // Le rappel n'empêche pas l'appel.
        assertThat(corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false)).get("appel").get("version").asInt()).isEqualTo(1);
    }

    @Test
    void unJourFermeNAPasCours() throws Exception {
        String adresse = "/api/jours-non-travailles?anneeId=" + annee;
        Map<String, Object> conge = Map.of("debut", LUNDI.toString(), "fin", LUNDI.plusDays(1).toString(), "type", "CONGE", "libelle", "Congé de l'école");
        texte(403, POST, adresse, surveillante, conge);
        String id = corps(200, POST, adresse, direction, conge).get(0).get("id").asText();
        assertThat(texte(409, POST, adresse, direction, conge)).contains("Congé de l'école");
        assertThat(texte(409, POST, adresse, direction, Map.of("debut", "2020-01-01", "fin", "2020-01-01", "type", "FERIE", "libelle", "Trop tôt"))).contains("dans l'année scolaire");
        assertThat(corps(200, GET, adresse, famille, null)).hasSize(1);
        assertThat(corps(200, GET, "/api/suivi-absences/journee?date=" + LUNDI, surveillante, null).get("ferme").asText()).isEqualTo("Congé de l'école");
        assertThat(texte(409, PUT, "/api/appels", loginDe(moussa), appel(0, false))).contains("Congé de l'école");
        JsonNode avecFetes = corps(200, POST, "/api/jours-non-travailles/fetes?anneeId=" + annee, direction, null);
        assertThat(avecFetes.size()).isGreaterThan(3);
        assertThat(corps(200, POST, "/api/jours-non-travailles/fetes?anneeId=" + annee, direction, null)).hasSameSizeAs(avecFetes);
        texte(204, DELETE, "/api/jours-non-travailles/" + id, direction, null);
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false));
    }

    @Test
    void auPremierCycleUnAppelParDemiJournee() throws Exception {
        jdbc.update("UPDATE niveau SET cycle = 'FONDAMENTAL_1' WHERE id = ?::uuid", niveau);
        cours(a, "LUNDI", 9);
        cours(a, "LUNDI", 15);
        JsonNode lus = corps(200, GET, "/api/appels?du=" + LUNDI, loginDe(moussa), null).get("cours");
        assertThat(lus.findValuesAsText("demiJournee")).containsExactly("MATIN", "APRES_MIDI");
        assertThat(lus.get(0).get("creneauId").isNull()).isTrue();
        Map<String, Object> matin = new HashMap<>(appel(0, false, absent(ali)));
        matin.remove("creneauId");
        corps(200, PUT, "/api/appels", loginDe(moussa), matin);
        assertThat(jdbc.queryForObject("SELECT demi_journee FROM absence WHERE eleve_id = ?::uuid", String.class, ali)).isEqualTo("MATIN");
        assertThat(pdf(GET, "/api/appels/feuille.pdf?classeId=" + a + "&du=" + LUNDI, surveillante)).contains("semaine du lundi", "Traoré Ali");
        texte(403, GET, "/api/appels/feuille.pdf?classeId=" + a + "&du=" + LUNDI, loginDe(sira), null);
        // Lundi matin manqué sur une seule semaine de deux demi-journées.
        JsonNode bilan = corps(200, GET, "/api/absences/eleve/" + ali + "/recapitulatif?debut=" + LUNDI + "&fin=" + LUNDI, direction, null);
        assertThat(bilan.get("tauxAssiduite").asDouble()).isEqualTo(50.0);
    }

    @Test
    void unSeuilAtteintSeVoitEtUnEleveARisqueEstSignale() throws Exception {
        jdbc.update("UPDATE etablissement SET seuil_alerte_absences_non_justifiees = 2 WHERE id = ?::uuid", ecole);
        jdbc.update("UPDATE classe SET professeur_principal_id = ?::uuid WHERE id = ?::uuid", moussa, a);
        regler(true);
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(0, false, absent(ali)));
        assertThat(messages(surveillante)).isEmpty();
        corps(200, PUT, "/api/appels", loginDe(moussa), appel(cours, LUNDI.minusWeeks(1), 0, false, absent(ali)));
        assertThat(messages(surveillante)).singleElement().asString().contains("Seuil d'absences atteint", "Ali Traoré a 2 absences non justifiées");
        JsonNode suivi = corps(200, GET, "/api/suivi-absences/a-traiter", surveillante, null);
        assertThat(suivi.get("seuils").findValuesAsText("eleve")).containsExactly("Ali Traoré");
        assertThat(suivi.get("risques").findValuesAsText("raison")).containsExactly("2 absences non justifiées en 30 jours");
        tache(seuils::signalerLesRisques);
        assertThat(messages(loginDe(moussa))).singleElement().asString().contains("Élèves à suivre en 7e A", "Ali Traoré");
        jdbc.update("INSERT INTO lettre_avertissement (id, eleve_id, classe_id, date_debut, date_fin, absences_non_justifiees, retards_non_justifies, contenu, chemin_pdf, date_generation, etablissement_id, saisi_par_utilisateur_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?, ?, 2, 0, 'Lettre', 'x.pdf', now(), ?::uuid, (SELECT id FROM utilisateur WHERE login = ?))", ali, a, LUNDI, JOUR, ecole, surveillante);
        assertThat(corps(200, GET, "/api/suivi-absences/a-traiter", surveillante, null).get("seuils")).isEmpty();
    }

    /** Comme le planificateur, pour cette école. */
    private void tache(Runnable action) {
        TenantContext.set(UUID.fromString(ecole));
        try {
            action.run();
        } finally {
            TenantContext.clear();
        }
    }

    private void regler(boolean messages) throws Exception {
        corps(200, PUT, "/api/reglage-absences", direction, Map.of("messagesActifs", messages, "messagesRetard", true, "delaiCorrection", 30, "rappelsActifs", true, "rappelMinutes", 15, "signalementMinutes", 30,
                "demiJourneeCycle1", true, "decrochageAbsences", 2, "decrochageBaisse", 3));
    }

    private void justifier(int attendu, String login, String eleve, String absence) throws Exception {
        MockMultipartFile photo = new MockMultipartFile("fichier", "mot.png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0});
        mvc.perform(multipart("/api/espace-eleve/absences/" + absence + "/justificatif").file(photo).param("eleveId", eleve).param("typeMotif", "FAMILIAL").param("motif", "Mariage")
                .header("Authorization", "Bearer " + jeton(login))).andExpect(status().is(attendu));
    }

    private int absences() {
        return jdbc.queryForObject("SELECT count(*) FROM absence WHERE etablissement_id = ?::uuid", Integer.class, ecole);
    }

    private static Map<String, Object> manuelle(String eleve) {
        return Map.of("eleveId", eleve, "date", JOUR.toString(), "type", "ABSENCE");
    }

    private Map<String, Object> appel(int version, boolean remplacer, Map<?, ?>... marques) {
        return appel(cours, LUNDI, version, remplacer, marques);
    }

    private Map<String, Object> appel(String cours, LocalDate jour, int version, boolean remplacer, Map<?, ?>... marques) {
        return Map.of("classeId", a, "creneauId", cours, "date", jour.toString(), "demiJournee", "MATIN", "marques", List.of(marques), "version", version, "remplacer", remplacer);
    }

    private static Map<String, Object> absent(String eleve) {
        return Map.of("eleveId", eleve, "type", "ABSENCE");
    }

    private static Map<String, Object> retard(String eleve, int minutes) {
        return Map.of("eleveId", eleve, "type", "RETARD", "minutes", minutes);
    }

    private String cours(String classe, String jour, int heure) {
        String id = id();
        jdbc.update("INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, jour_semaine, heure_debut, heure_fin, annee_scolaire_id, emploi_du_temps_id, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?::time, ?::time, ?::uuid, ?::uuid, ?::uuid)", id, classe, maths, moussa, salle, jour, heure + ":00", heure + 1 + ":00", annee, edt, ecole);
        return id;
    }
}
