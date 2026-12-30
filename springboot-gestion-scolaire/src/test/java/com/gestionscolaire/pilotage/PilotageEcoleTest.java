package com.gestionscolaire.pilotage;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.ByteArrayInputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** STA-01 à STA-06, automatismes 18 et 19. */
class PilotageEcoleTest extends EcoleNeuveTest {

    private static final String P = "/api/pilotage";
    private static final LocalDate AUJOURDHUI = LocalDate.now(), JOUR = dernierJourDeCours();

    @Autowired private SyntheseSemaine synthese;
    @Autowired private DemandesEtat demandes;

    private String a, b, maths, francais, moussa, sira, awa, bakary, coumba, trimestre, responsable, coursA, coursB, salle, edt;

    private static LocalDate dernierJourDeCours() {
        LocalDate jour = AUJOURDHUI.minusDays(1);
        return jour.getDayOfWeek() == DayOfWeek.SUNDAY ? jour.minusDays(2) : jour.getDayOfWeek() == DayOfWeek.SATURDAY ? jour.minusDays(1) : jour;
    }

    @BeforeEach
    void uneEcole() {
        a = classe("7e A", 45);
        b = classe("7e B", 45);
        maths = matiere("Mathématiques", 4);
        francais = matiere("Français", 4);
        moussa = enseignant("Moussa", "Diarra");
        sira = enseignant("Sira", "Coulibaly");
        awa = eleve(a, "Cissé", "Aïcha", "F");
        bakary = eleve(a, "Traoré", "Bakary", "M");
        coumba = eleve(b, "Keïta", "Coumba", "F");
        responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Ali", "Keïta");
        trimestre = id();
        jdbc.update("INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, etablissement_id) VALUES (?::uuid, 'Trimestre 1', ?::uuid, ?, ?, ?, ?::uuid)", trimestre, annee, debutAnnee, AUJOURDHUI.plusDays(20), AUJOURDHUI.plusDays(20), ecole);
        affecter(moussa, a, maths, 4);
        affecter(moussa, b, maths, 4);
        affecter(sira, a, francais, 4);
        salle = salle("Salle 1", 45, null);
        edt = id();
        jdbc.update("INSERT INTO emploi_du_temps (id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, etablissement_id) VALUES (?::uuid, ?::uuid, 1, 'PUBLIE', ?, now(), now(), ?::uuid)", edt, annee, JOUR, ecole);
        coursA = cours(a, 8);
        coursB = cours(b, 10);
    }

    private String cours(String classe, int heure) {
        String id = id();
        jdbc.update("INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, jour_semaine, heure_debut, heure_fin, annee_scolaire_id, emploi_du_temps_id, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?, ?, ?::uuid, ?::uuid, ?::uuid)", id, classe, maths, moussa, salle, JourSemaine.values()[JOUR.getDayOfWeek().ordinal()].name(), LocalTime.of(heure, 0), LocalTime.of(heure + 2, 0), annee, edt, ecole);
        return id;
    }

    /** Aïcha est absente, avec un mot des parents : elle compte quand même parmi les absents. */
    private void appelAvecUneAbsence() {
        String appel = id();
        jdbc.update("INSERT INTO appel_classe (id, classe_id, creneau_id, date_appel, demi_journee, statut, version, effectif, fait_le, recu_le, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?, 'MATIN', 'FAIT', 1, 2, now(), now(), ?::uuid)", appel, a, coursA, JOUR, ecole);
        jdbc.update("INSERT INTO absence (id, eleve_id, appel_id, creneau_id, date, type, statut_justification, date_saisie, saisi_par_utilisateur_id, etablissement_id) SELECT gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, ?, 'ABSENCE', 'JUSTIFIE', now(), id, ?::uuid FROM utilisateur WHERE login = ?", awa, appel, coursA, JOUR, ecole, direction);
    }

    private void note(String classe, String matiere, String enseignant, Map<String, Integer> notes) {
        String evaluation = id();
        jdbc.update("INSERT INTO evaluation (id, matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, date, bareme, coefficient, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, 'DEVOIR', ?, 20, 1, ?::uuid)", evaluation, matiere, classe, enseignant, trimestre, JOUR, ecole);
        notes.forEach((eleve, valeur) -> jdbc.update("INSERT INTO note (id, evaluation_id, eleve_id, valeur, saisi_par_utilisateur_id, date_saisie, etablissement_id) SELECT gen_random_uuid(), ?::uuid, ?::uuid, ?, id, now(), ?::uuid FROM utilisateur WHERE login = ?", evaluation, eleve, valeur, ecole, direction));
    }

    private void bulletin(String eleve, String classe, String periode, String moyenne, String statut) {
        jdbc.update("INSERT INTO bulletin (id, eleve_id, classe_id, periode_id, moyenne_generale, statut, version, date_generation, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, ?::numeric, ?, 1, now(), ?::uuid)", eleve, classe, periode, moyenne, statut, ecole);
    }

    private void nuit(Runnable tache) {
        TenantContext.set(UUID.fromString(ecole));
        try {
            tache.run();
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void laDirectionVoitLesChiffresEtCeQuiManque() throws Exception {
        appelAvecUneAbsence();
        note(a, maths, moussa, Map.of(awa, 14));
        bulletin(awa, a, trimestre, "12.50", "PUBLIE");
        bulletin(bakary, a, trimestre, "9.99", "BROUILLON");
        jdbc.update("UPDATE inscription SET statut = 'EN_ATTENTE', soumis_le = now() WHERE eleve_id = ?::uuid", coumba);

        JsonNode t = corps(200, GET, P + "/tableau", direction, null);
        assertThat(t.get("eleves").asInt()).isEqualTo(2);
        assertThat(t.get("filles").asInt()).isEqualTo(1);
        // Un seul appel compte : 1 absente sur 2 attendus. L'autre cours n'a pas d'appel.
        assertThat(t.get("semaines").findValuesAsText("absences").stream().mapToInt(Integer::parseInt).sum()).isEqualTo(1);
        assertThat(t.get("classes").get(0).get("absences").asDouble()).isEqualTo(50);
        assertThat(t.get("classes").get(1).get("absences").isNull()).isTrue();
        assertThat(t.get("appelsPrevus").asInt()).isEqualTo(2);
        assertThat(t.get("appelsManquants").findValuesAsText("classe")).containsExactly("7e B");
        // 7e A : une note manque en maths, rien en français. 7e B n'a plus d'élève admis, donc rien à saisir.
        assertThat(t.get("notesManquantes").findValuesAsText("manque")).containsExactly("1 note", "aucune évaluation");
        assertThat(t.get("reussite").get("reussite").asInt()).isEqualTo(50);
        assertThat(t.get("reussite").get("publies").asInt()).isEqualTo(1);
        assertThat(t.get("recouvrement").isNull()).isFalse();
        assertThat(t.get("points").findValuesAsText("titre")).contains("Inscription à valider");

        // Le responsable pédagogique ne voit ni l'argent, ni ce que la direction décide.
        JsonNode r = corps(200, GET, P + "/tableau", responsable, null);
        assertThat(r.get("recouvrement").isNull()).isTrue();
        assertThat(r.get("points").findValuesAsText("titre")).doesNotContain("Inscription à valider");
        assertThat(r.get("eleves").asInt()).isEqualTo(2);

        // La surveillance voit les statistiques, pas les notes à saisir ; la synthèse parle d'argent : elle reste à la direction.
        String surveillante = compte("SURVEILLANCE", "Fatou", "Koné");
        JsonNode s = corps(200, GET, P + "/tableau", surveillante, null);
        assertThat(s.get("periodeNotes").isNull()).isTrue();
        corps(403, GET, P + "/synthese", surveillante, null);
        corps(403, GET, P + "/synthese", responsable, null);
        assertThat(s.get("notesManquantes")).isEmpty();
        assertThat(s.get("appelsPrevus").asInt()).isEqualTo(2);

        for (String autre : List.of(compte("ECONOME", "Issa", "Touré"), compte("SECRETARIAT", "Mariam", "Ba"), loginDe(moussa), parent(awa))) {
            corps(403, GET, P + "/tableau", autre, null);
            corps(403, GET, P + "/etats", autre, null);
            corps(403, GET, P + "/annees", autre, null);
        }
    }

    @Test
    void lesResultatsSuiventLesNotesEtLEnseignantNeVoitQueLesSiens() throws Exception {
        note(a, maths, moussa, Map.of(awa, 20, bakary, 9));
        note(a, francais, sira, Map.of(awa, 10));
        bulletin(awa, a, trimestre, "15.00", "PUBLIE");

        JsonNode classes = corps(200, GET, P + "/resultats?periodeId=" + trimestre, direction, null).get("classes");
        assertThat(classes.findValuesAsText("classe")).containsExactly("7e A", "7e B");
        JsonNode septiemeA = classes.get(0), enMaths = septiemeA.get("matieres").get(1);
        assertThat(septiemeA.get("generale").get("moyenne").asDouble()).isEqualTo(15);
        assertThat(enMaths.get("matiere").asText()).isEqualTo("Mathématiques");
        assertThat(enMaths.get("enseignant").asText()).isEqualTo("Moussa Diarra");
        assertThat(enMaths.get("chiffres").get("moyenne").asDouble()).isEqualTo(14.5);
        assertThat(enMaths.get("chiffres").get("reussite").asInt()).isEqualTo(50);
        assertThat(enMaths.get("chiffres").get("repartition").toString()).isEqualTo("[0,0,0,0,1,0,0,0,0,1]");
        assertThat(septiemeA.get("matieres").get(0).get("chiffres").get("notes").asInt()).isEqualTo(1);
        assertThat(septiemeA.get("matieres").get(0).get("chiffres").get("reussite").asInt()).isEqualTo(100);

        // Sira n'enseigne que le français, en 7e A ; devenue professeure principale, elle voit toute la classe.
        JsonNode sien = corps(200, GET, P + "/resultats?periodeId=" + trimestre, loginDe(sira), null).get("classes");
        assertThat(sien).hasSize(1);
        assertThat(sien.get(0).get("matieres").findValuesAsText("matiere")).containsExactly("Français");
        assertThat(sien.get(0).get("generale").isNull()).isTrue();
        assertThat(pdf(GET, P + "/resultats/pdf?periodeId=" + trimestre, loginDe(sira))).contains("Français").doesNotContain("Mathématiques");
        jdbc.update("UPDATE classe SET professeur_principal_id = ?::uuid WHERE id = ?::uuid", sira, a);
        assertThat(corps(200, GET, P + "/resultats?periodeId=" + trimestre, loginDe(sira), null).get("classes").get(0).get("matieres")).hasSize(2);

        assertThat(pdf(GET, P + "/resultats/pdf?periodeId=" + trimestre, direction)).contains("7e A, notes sur 20", "14,50", "50 %");
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(appel(200, GET, P + "/resultats/excel?periodeId=" + trimestre, responsable, null).getContentAsByteArray()))) {
            assertThat(classeur.getSheet("Matières").getRow(2).getCell(4).getNumericCellValue()).isEqualTo(14.5);
        }
        corps(403, GET, P + "/resultats?periodeId=" + trimestre, parent(awa), null);
    }

    @Test
    void lEtatDecritLEcoleACetteDateEtNeBougePlusUneFoisEnvoye() throws Exception {
        LocalDate hier = AUJOURDHUI.minusDays(1);
        jdbc.update("UPDATE inscription SET origine = 'REDOUBLANT', type = 'REDOUBLEMENT' WHERE eleve_id = ?::uuid", bakary);
        jdbc.update("UPDATE eleve SET date_naissance = make_date(?, 1, 1), naissance_approximative = TRUE WHERE id = ?::uuid", debutAnnee.getYear() - 15, coumba);
        jdbc.update("UPDATE eleve SET statut_scolarite = 'SORTI' WHERE id = ?::uuid", awa);
        jdbc.update("INSERT INTO sortie_eleve (id, eleve_id, motif, date_sortie, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, 'DEMISSION', ?, ?::uuid)", awa, hier, ecole);
        jdbc.update("UPDATE enseignant SET sexe = 'F', diplome = 'Maîtrise' WHERE id = ?::uuid", sira);

        // La veille du départ, Aïcha est encore là.
        JsonNode avant = corps(200, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + hier.minusDays(1), direction, null).get("niveaux").get(0);
        assertThat(List.of(avant.get("garcons").asInt(), avant.get("filles").asInt(), avant.get("abandonsFilles").asInt())).containsExactly(1, 2, 0);

        JsonNode e = corps(200, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + hier, responsable, null), n = e.get("niveaux").get(0);
        assertThat(List.of(n.get("classes").asInt(), n.get("garcons").asInt(), n.get("filles").asInt(), n.get("redoublants").asInt(), n.get("nouveauxGarcons").asInt(), n.get("nouvellesFilles").asInt(), n.get("abandonsFilles").asInt())).containsExactly(2, 1, 1, 1, 0, 1, 1);
        assertThat(e.get("ages").get("ages").toString()).isEqualTo("[" + (debutAnnee.getYear() - 2013) + ",15]");
        assertThat(e.get("ages").get("niveaux").get(0).get("filles").toString()).isEqualTo("[0,1]");
        assertThat(e.get("departs").get(0).get("libelle").asText()).isEqualTo("Abandons");
        assertThat(e.get("personnel").get(0).get("femmes").asInt()).isEqualTo(1);
        assertThat(e.get("personnel").get(0).get("nonPrecise").asInt()).isEqualTo(1);
        assertThat(e.get("aVerifier").toString()).contains("Homme ou femme n'est pas indiqué pour 1 enseignant");

        corps(409, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + AUJOURDHUI.plusDays(1), direction, null);
        corps(409, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + debutAnnee.minusDays(1), direction, null);

        Map<String, Object> demande = Map.of("destinataire", "CAP", "objet", "Rentrée", "anneeId", annee, "dateSituation", hier.toString(), "aRendreLe", AUJOURDHUI.plusDays(5).toString());
        corps(403, POST, P + "/etats", responsable, demande);
        String id = corps(201, POST, P + "/etats", direction, demande).asText();
        nuit(demandes::rappeler);
        nuit(demandes::rappeler);
        assertThat(messages(direction)).filteredOn(m -> m.startsWith("État à envoyer")).hasSize(1).allMatch(m -> m.contains("pour le CAP"));
        assertThat(corps(200, GET, P + "/tableau", direction, null).get("points").findValuesAsText("titre")).contains("État à envoyer");

        corps(403, POST, P + "/etats/" + id + "/transmettre", responsable, Map.of());
        appel(204, POST, P + "/etats/" + id + "/transmettre", direction, Map.of("remarque", "Déposé au CAP"));
        eleve(a, "Sangaré", "Oumar", "M");
        assertThat(corps(200, GET, P + "/etats/" + id, direction, null).get("niveaux").get(0).get("garcons").asInt()).isEqualTo(1);
        assertThat(corps(200, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + hier, direction, null).get("niveaux").get(0).get("garcons").asInt()).isEqualTo(2);
        corps(409, DELETE, P + "/etats/" + id, direction, null);
        corps(409, POST, P + "/etats/" + id + "/transmettre", direction, Map.of());
        JsonNode liste = corps(200, GET, P + "/etats", responsable, null);
        assertThat(liste.get(0).get("remarque").asText()).isEqualTo("Déposé au CAP");
        assertThat(liste.get(0).get("transmisPar").asText()).isEqualTo("Awa Sidibé");

        assertThat(pdf(GET, P + "/etats/" + id + "/pdf", direction)).contains("État statistique au", "7e année", "Abandons", "Maîtrise");
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(appel(200, GET, P + "/etats/" + id + "/excel", direction, null).getContentAsByteArray()))) {
            assertThat(classeur.getSheet("Effectifs").getRow(2).getCell(0).getStringCellValue()).isEqualTo("Total");
            assertThat(classeur.getSheet("Effectifs").getRow(2).getCell(4).getNumericCellValue()).isEqualTo(2);
        }
        // L'état d'une école n'existe pas pour une autre.
        String autre = id(), login = compte("ADMINISTRATEUR", "Jean", "Dembélé");
        jdbc.update("INSERT INTO etablissement (id, nom, adresse, profil) VALUES (?::uuid, 'Autre École', 'Kayes', 'FONDAMENTAL')", autre);
        jdbc.update("UPDATE utilisateur SET etablissement_id = ?::uuid WHERE login = ?", autre, login);
        corps(404, GET, P + "/etats/" + id, login, null);
        corps(403, GET, P + "/etats/apercu?anneeId=" + annee + "&au=" + hier, login, null);
        corps(403, GET, P + "/resultats?periodeId=" + trimestre, login, null);
        assertThat(corps(200, GET, P + "/etats", login, null)).isEmpty();
    }

    @Test
    void lesAnneesSeComparentEtLesResultatsDeLEcoleAuDef() throws Exception {
        String avant = annee("2025-2026", debutAnnee.minusYears(1), debutAnnee.minusDays(1), "ARCHIVEE"), ancienne = id(), t3 = id();
        jdbc.update("INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, '9e A', 45, ?::uuid)", ancienne, niveau, avant, ecole);
        jdbc.update("INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, etablissement_id) VALUES (?::uuid, 'Trimestre 3', ?::uuid, ?, ?, ?, ?::uuid)", t3, avant, debutAnnee.minusDays(100), debutAnnee.minusDays(10), debutAnnee.minusDays(10), ecole);
        for (String eleve : List.of(awa, bakary)) {
            jdbc.update("INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, 'NOUVELLE', '2025-10-01', 'VALIDE', ?::uuid)", eleve, ancienne, avant, ecole);
            jdbc.update("INSERT INTO resultat_examen (id, eleve_id, annee_scolaire_id, examen, resultat, date_saisie, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 'DEF', ?, now(), ?::uuid)", eleve, avant, eleve.equals(awa) ? "ADMIS" : "AJOURNE", ecole);
        }
        bulletin(awa, ancienne, t3, "11.00", "PUBLIE");
        bulletin(bakary, ancienne, t3, "10.00", "PUBLIE");
        jdbc.update("INSERT INTO decision_fin_annee (id, eleve_id, annee_scolaire_id, type_decision, statut, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 'PASSAGE', 'VALIDEE', ?::uuid)", awa, avant, ecole);

        JsonNode annees = corps(200, GET, P + "/annees", responsable, null);
        assertThat(annees.findValuesAsText("annee")).containsExactly("2025-2026", "2026-2027");
        assertThat(annees.findValuesAsText("eleves")).containsExactly("2", "3");
        assertThat(annees.get(1).get("enCours").asBoolean()).isTrue();
        assertThat(annees.get(0).get("reussite").asInt()).isEqualTo(100);
        assertThat(annees.get(0).get("tauxPassage").asInt()).isEqualTo(100);
        JsonNode def = annees.get(0).get("examens").get(0);
        assertThat(List.of(def.get("presentes").asInt(), def.get("admis").asInt(), def.get("taux").asInt(), def.get("interne").asInt())).containsExactly(2, 1, 50, 100);
        appel(200, GET, P + "/annees/excel", direction, null);
    }

    @Test
    void laSyntheseTientSurUnePageEtPartUneFoisLeJourChoisi() throws Exception {
        appelAvecUneAbsence();
        for (int i = 0; i < 12; i++) {
            String c = classe("7e " + (char) ('C' + i), 45);
            eleve(c, "Élève" + i, "Prénom", "M");
            affecter(enseignant("Prof" + i, "Nom" + i), c, maths, 4);
        }
        byte[] page = appel(200, GET, P + "/synthese", direction, null).getContentAsByteArray();
        try (PDDocument document = PDDocument.load(page)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
        }
        assertThat(pdf(GET, P + "/synthese", direction)).contains("Synthèse de la semaine", "50 %", "1 sur 2", "Moussa Diarra : 1 appel", "et ");

        assertThat(corps(200, GET, P + "/reglages", direction, null).get("jourSynthese").asInt()).isEqualTo(1);
        corps(403, PUT, P + "/reglages", responsable, Map.of("jourSynthese", 0));
        corps(400, PUT, P + "/reglages", direction, Map.of("jourSynthese", 8));
        int demain = AUJOURDHUI.plusDays(1).getDayOfWeek().getValue();
        appel(204, PUT, P + "/reglages", direction, Map.of("jourSynthese", demain));
        nuit(synthese::annoncer);
        assertThat(messages(direction)).noneMatch(m -> m.startsWith("Synthèse"));
        appel(204, PUT, P + "/reglages", direction, Map.of("jourSynthese", AUJOURDHUI.getDayOfWeek().getValue()));
        nuit(synthese::annoncer);
        jdbc.update("UPDATE notification_interne SET lue = TRUE WHERE etablissement_id = ?::uuid", ecole);
        nuit(synthese::annoncer);
        assertThat(messages(direction)).filteredOn(m -> m.startsWith("Synthèse")).hasSize(1).allMatch(m -> m.contains("Absences de la semaine passée : 50 %"));
    }
}
