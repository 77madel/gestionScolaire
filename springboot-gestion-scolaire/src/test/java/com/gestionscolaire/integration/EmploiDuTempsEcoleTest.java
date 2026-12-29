package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Emploi du temps des écoles : composer, contrôler, publier, remplacer (cahier V2, EDT-01 à EDT-10). */
class EmploiDuTempsEcoleTest extends EcoleNeuveTest {

    private static final String EDT = "/api/emplois-du-temps";
    private static final LocalDate JOUR = LocalDate.now(), LUNDI = JOUR.with(TemporalAdjusters.next(DayOfWeek.MONDAY));

    private String a, b, maths, francais, moussa, sira, salle1, salle2;

    @BeforeEach
    void uneEcole() {
        a = classe("7e A", 45);
        b = classe("7e B", 45);
        salle1 = salle("Salle 1", 45, null);
        salle2 = salle("Salle 2", 45, null);
        maths = matiere("Mathématiques", 4);
        francais = matiere("Français", 5);
        moussa = enseignant("Moussa", "Diarra");
        sira = enseignant("Sira", "Coulibaly");
        for (String classe : List.of(a, b)) {
            affecter(moussa, classe, maths, 4);
            affecter(sira, classe, francais, 5);
        }
    }

    @Test
    void unEmploiDuTempsSeComposeSePublieEtSeLit() throws Exception {
        String famille = parent(eleve(a, "Traoré", "Ali", "M"), eleve(b, "Traoré", "Binta", "F"));
        String projet = projet();
        JsonNode r = generer(projet, false);
        assertThat(r.get("demandes").asInt()).isEqualTo(18);
        assertThat(r.get("places").asInt()).isEqualTo(18);
        assertThat(r.get("controle").get("manques")).isEmpty();
        assertThat(r.get("controle").get("problemes")).isEmpty();
        JsonNode cours = corps(200, GET, EDT + "/" + projet + "/cours", direction, null);
        sansConflit(cours);
        assertThat(cours.findValuesAsText("salleId")).containsOnly(salle1, salle2);
        // Rien ne change pour l'école tant que le projet n'est pas publié.
        assertThat(corps(200, GET, "/api/creneaux-edt/classe/" + a + "?anneeScolaireId=" + annee, direction, null)).isEmpty();
        assertThat(messages(famille)).isEmpty();

        publier(200, projet, debutAnnee, false);
        assertThat(corps(200, GET, "/api/creneaux-edt/classe/" + a + "?anneeScolaireId=" + annee, famille, null)).hasSize(9);
        assertThat(corps(200, GET, "/api/creneaux-edt/enseignant/" + moussa + "?anneeScolaireId=" + annee, direction, null)).hasSize(8);
        assertThat(messages(famille)).singleElement().asString().contains("Emploi du temps disponible", "7e A, 7e B");
        assertThat(messages(loginDe(moussa))).hasSize(1);
        assertThat(pdf(GET, "/api/export/edt/classe/" + a + "/pdf?anneeScolaireId=" + annee, direction)).contains("École Neuve", "7e A", "Lundi", "Mathématiques", "Moussa Diarra", "version 1");
        assertThat(pdf(GET, "/api/export/edt/enseignant/" + sira + "/pdf?anneeScolaireId=" + annee, direction)).contains("Sira Coulibaly", "7e B");

        // Une version publiée ne se retouche pas.
        texte(409, DELETE, EDT + "/" + projet + "/cours/" + cours.get(0).get("id").asText(), direction, null);
        texte(409, DELETE, EDT + "/" + projet, direction, null);
    }

    @Test
    void uneNouvelleVersionSAppliqueASaDateEtNePrevientQueCeuxQuElleTouche() throws Exception {
        String premiere = projet();
        cours(201, premiere, a, maths, moussa, salle1, "LUNDI", 8);
        cours(201, premiere, b, francais, sira, salle2, "LUNDI", 8);
        publier(409, premiere, debutAnnee, false);
        publier(200, premiere, debutAnnee, true);
        String parentA = parent(eleve(a, "Keïta", "Ali", "M")), parentB = parent(eleve(b, "Keïta", "Binta", "F"));

        String seconde = projet();
        assertThat(texte(409, POST, EDT + "/projet?anneeScolaireId=" + annee, direction, null)).contains("déjà en préparation");
        JsonNode copies = corps(200, GET, EDT + "/" + seconde + "/cours", direction, null);
        assertThat(copies).hasSize(2);
        String deA = copies.get(0).get("classeId").asText().equals(a) ? copies.get(0).get("id").asText() : copies.get(1).get("id").asText();
        corps(200, PUT, EDT + "/" + seconde + "/cours/" + deA, direction, saisie(a, maths, moussa, salle1, "MARDI", 9));
        assertThat(texte(409, POST, EDT + "/" + seconde + "/publier", direction, Map.of("dateEffet", JOUR.minusDays(1), "accepterManques", true))).contains("aujourd'hui ou plus tard");
        LocalDate effet = JOUR.plusDays(10);
        publier(200, seconde, effet, true);

        JsonNode versions = corps(200, GET, EDT + "?anneeScolaireId=" + annee, direction, null);
        assertThat(versions.findValuesAsText("version")).containsExactly("2", "1");
        assertThat(versions.findValuesAsText("enVigueur")).containsExactly("false", "true");
        assertThat(versions.get(1).get("finEffet").asText()).isEqualTo(effet.minusDays(1).toString());
        assertThat(corps(200, GET, "/api/creneaux-edt/classe/" + a + "?anneeScolaireId=" + annee, direction, null).get(0).get("jourSemaine").asText()).isEqualTo("LUNDI");
        assertThat(messages(parentA)).singleElement().asString().contains("L'emploi du temps change");
        assertThat(messages(parentB)).isEmpty();
        assertThat(messages(loginDe(moussa))).hasSize(2);
        assertThat(messages(loginDe(sira))).hasSize(1);
    }

    @Test
    void lesConflitsSontRefusesEtExpliques() throws Exception {
        String projet = projet();
        String premier = cours(201, projet, a, maths, moussa, salle1, "LUNDI", 8).get(0).get("id").asText();
        assertThat(refus(projet, b, maths, moussa, salle2, "LUNDI", 8)).contains("Moussa Diarra a déjà cours en 7e A le lundi de 8 h à 9 h");
        assertThat(refus(projet, b, francais, sira, salle1, "LUNDI", 8)).contains("est déjà prise par 7e A");
        assertThat(refus(projet, a, francais, sira, salle2, "LUNDI", 8)).contains("la classe 7e A a déjà Mathématiques");
        assertThat(refus(projet, a, francais, moussa, salle2, "MARDI", 8)).contains("pas affecté");
        // Le cours lui-même ne se gêne pas.
        corps(200, PUT, EDT + "/" + projet + "/cours/" + premier, direction, saisie(a, maths, moussa, salle2, "LUNDI", 8));
        appel(204, DELETE, EDT + "/" + projet + "/cours/" + corps(200, GET, EDT + "/" + projet + "/cours", direction, null).get(0).get("id").asText(), direction, null);
        appel(204, DELETE, EDT + "/" + projet, direction, null);
        assertThat(corps(200, GET, EDT + "?anneeScolaireId=" + annee, direction, null)).isEmpty();
    }

    @Test
    void unVacataireNaCoursQuAuxHeuresOuIlPeutVenir() throws Exception {
        corps(200, PUT, "/api/disponibilites/" + moussa + "?anneeScolaireId=" + annee, direction, List.of(
                Map.of("jour", "MARDI", "debut", "08:00", "fin", "12:00", "disponible", true), Map.of("jour", "JEUDI", "debut", "08:00", "fin", "12:00", "disponible", true)));
        String projet = projet();
        assertThat(generer(projet, false).get("places").asInt()).isEqualTo(18);
        for (JsonNode c : corps(200, GET, EDT + "/" + projet + "/cours", direction, null)) {
            if (c.get("enseignantId").asText().equals(moussa)) {
                assertThat(c.get("jour").asText()).isIn("MARDI", "JEUDI");
            }
        }
        assertThat(refus(projet, a, maths, moussa, salle1, "LUNDI", 8)).contains("n'est pas disponible");
        // Une demi-journée de moins, et la direction sait pourquoi tout ne tient pas.
        corps(200, PUT, "/api/disponibilites/" + moussa + "?anneeScolaireId=" + annee, direction, List.of(Map.of("jour", "MARDI", "debut", "08:00", "fin", "12:00", "disponible", true)));
        JsonNode r = generer(projet, true);
        assertThat(r.get("places").asInt()).isEqualTo(14);
        assertThat(r.get("controle").toString()).contains("8 cours à faire pour 4 heures où il ou elle peut venir", "élargissez ses disponibilités");
    }

    @Test
    void desClassesReuniesOntUnSeulCours() throws Exception {
        jdbc.update("UPDATE affectation_enseignant SET code_regroupement = 'EPS' WHERE enseignant_id = ?::uuid", moussa);
        String projet = projet();
        assertThat(generer(projet, false).get("places").asInt()).isEqualTo(14);
        JsonNode cours = corps(200, GET, EDT + "/" + projet + "/cours", direction, null);
        assertThat(cours).hasSize(18);
        sansConflit(cours);
        assertThat(corps(200, GET, EDT + "/" + projet + "/controle", direction, null).toString()).isEqualTo("{\"problemes\":[],\"manques\":[]}");
        // Le cours commun se retire pour les deux classes à la fois.
        String commun = "";
        for (JsonNode c : cours) {
            commun = c.get("codeRegroupement").isNull() ? commun : c.get("id").asText();
        }
        appel(204, DELETE, EDT + "/" + projet + "/cours/" + commun, direction, null);
        JsonNode manques = corps(200, GET, EDT + "/" + projet + "/controle", direction, null).get("manques");
        assertThat(manques).hasSize(1);
        assertThat(manques.get(0).get("classe").asText()).isEqualTo("7e A + 7e B");
        assertThat(manques.get(0).get("places").asInt()).isEqualTo(3);
    }

    @Test
    void lesHorairesLesSallesEtLaVacationSontSuivis() throws Exception {
        String labo = salle("Labo", 30, "Laboratoire"), sciences = matiere("Sciences", 2), ali = enseignant("Ali", "Maïga");
        jdbc.update("UPDATE matiere SET type_salle = 'laboratoire' WHERE id = ?::uuid", sciences);
        affecter(ali, a, sciences, 2);
        jdbc.update("UPDATE classe SET vacation = 'MATIN', salle_id = ?::uuid WHERE id = ?::uuid", salle1, a);
        jdbc.update("UPDATE classe SET vacation = 'APRES_MIDI', salle_id = ?::uuid WHERE id = ?::uuid", salle1, b);
        corps(200, PUT, "/api/grilles-horaires", direction, grille(null, "MATIN", 55, 7, 12));
        JsonNode grilles = corps(200, PUT, "/api/grilles-horaires", direction, grille(null, "APRES_MIDI", 55, 13, 18));
        assertThat(grilles.findValuesAsText("vacation")).containsExactly("JOURNEE", "MATIN", "APRES_MIDI");
        assertThat(texte(409, PUT, "/api/grilles-horaires", direction, grille(null, "MATIN", 200, 7, 9))).contains("Aucun cours de 200 minutes");
        String projet = projet();
        JsonNode r = generer(projet, false);
        assertThat(r.get("controle").get("manques").toString()).contains("Sciences", "7e B").doesNotContain("7e A");
        for (JsonNode c : corps(200, GET, EDT + "/" + projet + "/cours", direction, null)) {
            boolean matin = c.get("debut").asText().compareTo("12:00") < 0;
            assertThat(matin).isEqualTo(c.get("classeId").asText().equals(a));
            assertThat(c.get("salleId").asText()).isEqualTo(c.get("matiereId").asText().equals(sciences) ? labo : salle1);
        }
    }

    @Test
    void leControleDitCeQuiBloque() throws Exception {
        matiere("Dessin", 20);
        String projet = projet();
        String controle = texte(200, GET, EDT + "/" + projet + "/controle", direction, null);
        assertThat(controle).contains("29 cours demandés pour 28 heures", "Retirez 1 heure(s)", "Sans enseignant : Dessin");
        jdbc.update("DELETE FROM affectation_enseignant WHERE enseignant_id = ?::uuid AND classe_id = ?::uuid", moussa, a);
        cours(201, projet, b, maths, moussa, salle1, "LUNDI", 8);
        jdbc.update("DELETE FROM affectation_enseignant WHERE enseignant_id = ?::uuid", moussa);
        assertThat(texte(200, GET, EDT + "/" + projet + "/controle", direction, null)).contains("Moussa Diarra n'est plus affecté à Mathématiques");
    }

    @Test
    void unAbsentEstRemplaceParQuelquUnDeLibre() throws Exception {
        String famille = parent(eleve(a, "Traoré", "Ali", "M"));
        String libre = enseignant("Awa", "Koné"), occupe = enseignant("Issa", "Touré"), histoire = matiere("Histoire", 1);
        jdbc.update("UPDATE enseignant SET specialite = 'Mathématiques' WHERE id = ?::uuid", libre);
        affecter(occupe, b, histoire, 1);
        String projet = projet();
        String duLundi = cours(201, projet, a, maths, moussa, salle1, "LUNDI", 8).get(0).get("id").asText();
        cours(201, projet, b, histoire, occupe, salle2, "LUNDI", 8);
        publier(200, projet, debutAnnee, true);
        String surveillante = compte("SURVEILLANCE", "Rokia", "Cissé");

        JsonNode touches = corps(200, GET, "/api/remplacements/cours?enseignantId=" + moussa + "&debut=" + LUNDI + "&fin=" + LUNDI.plusDays(3), surveillante, null);
        assertThat(touches).hasSize(1);
        JsonNode candidats = touches.get(0).get("candidats");
        assertThat(candidats.findValuesAsText("enseignant")).containsExactly("Awa Koné", "Sira Coulibaly");
        assertThat(candidats.get(0).get("competent").asBoolean()).isTrue();

        assertThat(texte(409, POST, "/api/remplacements", surveillante, absence(duLundi, LUNDI, occupe))).contains("Issa Touré a déjà cours en 7e B");
        assertThat(texte(409, POST, "/api/remplacements", surveillante, absence(duLundi, LUNDI.plusDays(1), libre))).contains("n'est pas prévu");
        JsonNode notes = corps(200, POST, "/api/remplacements", surveillante, absence(duLundi, LUNDI, libre));
        assertThat(notes.get(0).get("motif").asText()).isEqualTo("Paludisme");
        assertThat(messages(loginDe(libre))).singleElement().asString().contains("Vous remplacez Moussa Diarra", "7e A, Mathématiques");
        assertThat(messages(famille)).last().asString().contains("remplacé").doesNotContain("Paludisme");
        String vu = texte(200, GET, "/api/creneaux-edt/classe/" + a + "/changements?debut=" + LUNDI + "&fin=" + LUNDI, famille, null);
        assertThat(vu).contains("Awa Koné").doesNotContain("Paludisme");

        // Celui qui remplace n'est plus libre ; annuler rend le cours à son enseignant.
        appel(204, DELETE, "/api/remplacements/" + notes.get(0).get("id").asText(), surveillante, null);
        assertThat(corps(200, GET, "/api/remplacements?debut=" + LUNDI + "&fin=" + LUNDI, surveillante, null)).isEmpty();
        assertThat(messages(loginDe(libre))).last().asString().contains("Remplacement annulé");
        corps(200, POST, "/api/remplacements", surveillante, absence(duLundi, LUNDI, null));
        assertThat(messages(famille)).last().asString().contains("n'ont pas lieu");
    }

    @Test
    void celuiQuiRemplaceVoitLeCoursDansSaJournee() throws Exception {
        DayOfWeek aujourdhui = JOUR.getDayOfWeek();
        if (aujourdhui == DayOfWeek.SUNDAY) {
            return;
        }
        String jour = List.of("LUNDI", "MARDI", "MERCREDI", "JEUDI", "VENDREDI", "SAMEDI").get(aujourdhui.ordinal());
        String projet = projet(), cours = cours(201, projet, a, maths, moussa, salle1, jour, 8).get(0).get("id").asText();
        publier(200, projet, debutAnnee, true);
        assertThat(journee(moussa)).hasSize(1);
        corps(200, POST, "/api/remplacements", direction, absence(cours, JOUR, sira));
        assertThat(journee(moussa)).isEmpty();
        assertThat(journee(sira)).hasSize(1);
        // Une nouvelle version garde le remplacement sur le même cours.
        String suite = projet();
        cours(201, suite, b, maths, moussa, salle1, jour, 10);
        publier(200, suite, JOUR, true);
        assertThat(journee(sira)).hasSize(1);
        assertThat(journee(moussa)).hasSize(1);
    }

    @Test
    void unCoursDeplaceNePrendPasUnePlaceOccupee() throws Exception {
        String projet = projet();
        String cours = cours(201, projet, a, maths, moussa, salle1, "LUNDI", 8).get(0).get("id").asText();
        cours(201, projet, a, francais, sira, salle1, "MARDI", 8);
        cours(201, projet, b, francais, sira, salle1, "MARDI", 9);
        cours(201, projet, b, maths, moussa, salle2, "MARDI", 10);
        publier(200, projet, debutAnnee, true);
        LocalDate mardi = LUNDI.plusDays(1);
        assertThat(texte(409, POST, "/api/remplacements/deplacement", direction, deplacement(cours, mardi, 8, salle2))).contains("La classe 7e A a déjà Français");
        assertThat(texte(409, POST, "/api/remplacements/deplacement", direction, deplacement(cours, mardi, 9, salle1))).contains("est déjà prise par 7e B");
        assertThat(texte(409, POST, "/api/remplacements/deplacement", direction, deplacement(cours, mardi, 10, salle1))).contains("Moussa Diarra a déjà cours en 7e B");
        JsonNode note = corps(200, POST, "/api/remplacements/deplacement", direction, deplacement(cours, mardi, 11, salle1));
        assertThat(note.get(0).get("nouvelleDate").asText()).isEqualTo(mardi.toString());
        assertThat(messages(loginDe(moussa))).last().asString().contains("est déplacé le", "de 11 h à 12 h");
    }

    @Test
    void chacunNeFaitQueCeQueSonRoleOuvre() throws Exception {
        String projet = projet(), maitre = loginDe(moussa), secretaire = compte("SECRETARIAT", "Rokia", "Konaté"), surveillante = compte("SURVEILLANCE", "Sira", "Cissé"),
                responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Oumar", "Sow"), eleve = parent(eleve(a, "Traoré", "Ali", "M"));
        for (String login : List.of(maitre, secretaire, eleve)) {
            appel(403, GET, EDT + "?anneeScolaireId=" + annee, login, null);
            appel(403, GET, "/api/remplacements?debut=" + JOUR + "&fin=" + JOUR, login, null);
        }
        appel(200, GET, EDT + "/" + projet + "/cours", surveillante, null);
        appel(403, POST, EDT + "/" + projet + "/generer", surveillante, Map.of("recommencer", false));
        appel(200, POST, EDT + "/" + projet + "/generer", responsable, Map.of("recommencer", false));

        // Une autre école ne touche pas à ce projet.
        String autre = direction;
        creerUneAutreEcole();
        appel(403, GET, EDT + "/" + projet + "/cours", direction, null);
        assertThat(autre).isNotEqualTo(direction);
    }

    // --- Raccourcis ---

    private void creerUneAutreEcole() {
        ecole = id();
        jdbc.update("INSERT INTO etablissement (id, nom, adresse, profil) VALUES (?::uuid, 'Autre école', 'Kayes', 'FONDAMENTAL')", ecole);
        direction = compte("ADMINISTRATEUR", "Ibrahim", "Ba");
    }

    private JsonNode journee(String enseignant) throws Exception {
        return corps(200, GET, "/api/creneaux-edt/enseignant/" + enseignant + "/aujourdhui?anneeScolaireId=" + annee, loginDe(enseignant), null);
    }

    private Map<String, Object> absence(String cours, LocalDate date, String remplacant) {
        Map<String, Object> choix = new HashMap<>(Map.of("creneauId", cours, "date", date));
        choix.put("remplacantId", remplacant);
        return Map.of("enseignantId", moussa, "debut", date, "fin", date, "motif", "Paludisme", "cours", List.of(choix));
    }

    private static Map<String, Object> deplacement(String cours, LocalDate vers, int heure, String salle) {
        return Map.of("creneauId", cours, "date", LUNDI, "nouvelleDate", vers, "debut", h(heure), "fin", h(heure + 1), "salleId", salle);
    }

    private static Map<String, Object> grille(String cycle, String vacation, int duree, int debut, int fin) {
        List<Map<String, Object>> plages = new ArrayList<>();
        for (String jour : List.of("LUNDI", "MARDI", "MERCREDI", "JEUDI", "VENDREDI", "SAMEDI")) {
            plages.add(Map.of("jour", jour, "debut", h(debut), "fin", h(fin)));
        }
        Map<String, Object> grille = new HashMap<>(Map.of("vacation", vacation, "dureeMinutes", duree, "plages", plages));
        grille.put("cycle", cycle);
        return grille;
    }

    private String projet() throws Exception {
        return corps(201, POST, EDT + "/projet?anneeScolaireId=" + annee, direction, null).get("id").asText();
    }

    private JsonNode generer(String projet, boolean recommencer) throws Exception {
        return corps(200, POST, EDT + "/" + projet + "/generer", direction, Map.of("recommencer", recommencer));
    }

    private void publier(int attendu, String projet, LocalDate effet, boolean accepter) throws Exception {
        appel(attendu, POST, EDT + "/" + projet + "/publier", direction, Map.of("dateEffet", effet, "accepterManques", accepter));
    }

    private JsonNode cours(int attendu, String projet, String classe, String matiere, String enseignant, String salle, String jour, int heure) throws Exception {
        return corps(attendu, POST, EDT + "/" + projet + "/cours", direction, saisie(classe, matiere, enseignant, salle, jour, heure));
    }

    private String refus(String projet, String classe, String matiere, String enseignant, String salle, String jour, int heure) throws Exception {
        return cours(409, projet, classe, matiere, enseignant, salle, jour, heure).toString();
    }

    private static Map<String, Object> saisie(String classe, String matiere, String enseignant, String salle, String jour, int heure) {
        return Map.of("classeId", classe, "matiereId", matiere, "enseignantId", enseignant, "salleId", salle, "jour", jour, "debut", h(heure), "fin", h(heure + 1));
    }

    private static String h(int heure) {
        return String.format("%02d:00", heure);
    }

    /** À une même heure, une classe, un enseignant et une salle n'ont qu'un cours, sauf classes réunies. */
    private static void sansConflit(JsonNode cours) {
        Set<String> pris = new HashSet<>();
        for (JsonNode c : cours) {
            String heure = c.get("jour").asText() + c.get("debut").asText(), groupe = c.get("codeRegroupement").isNull() ? c.get("id").asText() : c.get("codeRegroupement").asText();
            assertThat(pris.add(c.get("classeId").asText() + heure)).isTrue();
            for (String champ : List.of("enseignantId", "salleId")) {
                assertThat(pris.stream().filter(p -> p.startsWith(c.get(champ).asText() + heure)).allMatch(p -> p.endsWith(groupe))).isTrue();
                pris.add(c.get(champ).asText() + heure + groupe);
            }
        }
    }
}
