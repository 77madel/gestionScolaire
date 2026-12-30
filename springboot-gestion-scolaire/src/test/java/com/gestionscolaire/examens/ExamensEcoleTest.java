package com.gestionscolaire.examens;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** EXA-01 à EXA-04, EDT-11 et automatisme 16. */
class ExamensEcoleTest extends EcoleNeuveTest {

    @Autowired private SessionsExamen sessions;

    private Map<String, Object> saisie(String type, LocalDate debut, LocalDate limite, String... classes) {
        Map<String, Object> s = new HashMap<>(Map.of("anneeScolaireId", annee, "type", type, "libelle", type + " essai", "classes", List.of(classes)));
        s.put("dateDebut", debut);
        s.put("dateFin", debut == null ? null : debut.plusDays(5));
        s.put("dateLimiteDossiers", limite);
        return s;
    }

    private String creer(Map<String, Object> saisie) throws Exception {
        return corps(201, POST, "/api/examens", direction, saisie).get("id").asText();
    }

    private static LocalDate lundi() {
        LocalDate j = LocalDate.now().plusDays(20);
        while (j.getDayOfWeek() != DayOfWeek.MONDAY) {
            j = j.plusDays(1);
        }
        return j;
    }

    @Test
    void laListeDuDefSeFaitSeuleEtDitCeQuiManque() throws Exception {
        niveau = niveau("9e année", 9);
        String classe = classe("9e A", 40);
        String awa = eleve(classe, "Traoré", "Awa", "F");
        String responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Ali", "Keïta");
        String session = creer(saisie("DEF", LocalDate.now().plusDays(40), LocalDate.now().plusDays(20), classe));

        assertThat(messages(responsable)).singleElement().asString().contains("Dossiers à corriger");
        JsonNode c = corps(200, GET, "/api/examens/" + session + "/candidats", responsable, null).get("candidats").get(0);
        String id = c.get("id").asText();
        assertThat(c.get("statut").asText()).isEqualTo("ANOMALIE");
        assertThat(c.get("anomalies").toString()).contains("Il manque");

        // Deux sessions du même examen ne se partagent pas une classe.
        texte(409, POST, "/api/examens", direction, saisie("DEF", null, null, classe));
        assertThat(texte(409, POST, "/api/examens/" + session + "/candidats/transmettre", direction, Map.of("candidats", List.of(id), "le", LocalDate.now(), "malgreTout", false))).contains("complet");

        // Les pièces demandées se choisissent : sans rien exiger, il reste l'identité à comparer.
        JsonNode modele = corps(200, GET, "/api/examens/modeles/DEF", direction, null);
        texte(200, PUT, "/api/examens/modeles/DEF", direction, Map.of("titre", "Candidats au DEF", "pieces", List.of(), "photo", false, "parents", false, "matriculeOfficiel", false, "colonnes",
                List.of(Map.of("champ", "NUMERO", "titre", "N°"), Map.of("champ", "NOM_COMPLET", "titre", "Candidat"), Map.of("champ", "TEXTE", "titre", "Émargement"))));
        assertThat(modele.get("colonnes")).isNotEmpty();
        assertThat(corps(200, GET, "/api/examens/" + session + "/candidats", direction, null).get("candidats").get(0).get("statut").asText()).isEqualTo("A_VERIFIER");
        appel(204, POST, "/api/examens/" + session + "/candidats/identites", direction, Map.of("candidats", List.of(id)));
        appel(204, POST, "/api/examens/" + session + "/candidats/transmettre", direction, Map.of("candidats", List.of(id), "le", LocalDate.now(), "malgreTout", false));
        assertThat(corps(200, GET, "/api/examens/" + session + "/candidats", direction, null).get("candidats").get(0).get("statut").asText()).isEqualTo("TRANSMIS");
        assertThat(pdf(GET, "/api/examens/" + session + "/candidats/pdf", direction)).contains("Candidats au DEF", "Émargement", "Awa");
        assertThat(appel(200, GET, "/api/examens/" + session + "/candidats/excel", direction, null).getContentAsByteArray()).startsWith('P', 'K');
        texte(409, DELETE, "/api/examens/" + session, direction, null);

        // Un nouvel élève rejoint la liste le lendemain matin.
        eleve(classe, "Diallo", "Moussa", "M");
        TenantContext.set(UUID.fromString(ecole));
        sessions.suivre();
        TenantContext.clear();
        assertThat(corps(200, GET, "/api/examens/" + session + "/candidats", direction, null).get("candidats")).hasSize(2);

        // Le résultat officiel arrive chez la famille.
        String parent = parent(awa);
        appel(204, PUT, "/api/examens/" + session + "/resultats", direction, Map.of("resultats", List.of(Map.of("candidatId", id, "resultat", "ADMIS", "mention", "Bien"))));
        assertThat(corps(200, GET, "/api/espace-eleve/examens/" + awa, parent, null).get(0).get("resultat").asText()).isEqualTo("ADMIS");
        texte(403, GET, "/api/examens?anneeScolaireId=" + annee, parent, null);
    }

    @Test
    void unExamenBlancSePrepareSeCorrigeSansNomEtDonneSesResultats() throws Exception {
        String a = classe("7e A", 40), b = classe("7e B", 40), maths = matiere("Maths", 5), francais = matiere("Français", 5);
        String prof = enseignant("Moussa", "Koné"), autre = enseignant("Oumou", "Diarra");
        affecter(prof, a, maths, 5);
        affecter(autre, a, francais, 5);
        List<String> eleves = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            eleves.add(eleve(a, "Camara" + i, "Ali", "M"));
            eleves.add(eleve(b, "Sow" + i, "Ina", "F"));
        }
        String parent = parent(eleves.get(0));
        String s = "/api/examens/" + creer(saisie("BLANC", lundi(), null, a, b));
        texte(409, POST, s + "/annoncer", direction, null);

        JsonNode p = corps(200, POST, s + "/epreuves/proposer", direction, Map.of("premierJour", lundi(), "plages", List.of(Map.of("debut", "08:00", "fin", "10:00"))));
        assertThat(p.get("epreuves")).hasSize(2);
        assertThat(p.get("epreuves").get(0).get("jour").asText()).isNotEqualTo(p.get("epreuves").get(1).get("jour").asText());
        String s1 = salle("Salle 1", 4, "STANDARD"), s2 = salle("Salle 2", 4, "STANDARD");
        assertThat(texte(409, POST, s + "/salles", direction, Map.of("salles", List.of(s1), "melanger", true))).contains("Il manque 2 place");
        p = corps(200, POST, s + "/salles", direction, Map.of("salles", List.of(s1, s2), "melanger", true));
        assertThat(p.get("epreuves").get(0).get("salles")).hasSize(2);
        p = corps(200, POST, s + "/surveillants/proposer", direction, Map.of("parSalle", 1));
        assertThat(p.get("conflits")).isEmpty();
        assertThat(p.get("manques")).isEmpty();

        // Le même enseignant dans deux salles à la fois est refusé.
        String e1 = p.get("epreuves").get(0).get("id").asText();
        texte(409, PUT, s + "/epreuves/" + e1 + "/surveillants", direction, Map.of("surveillants", List.of(Map.of("salleId", s1, "enseignantId", prof), Map.of("salleId", s2, "enseignantId", prof))));

        // Le correcteur : celui de la matière, ou un choix de l'école.
        for (JsonNode e : p.get("epreuves")) {
            Map<String, Object> dto = new HashMap<>(Map.of("matiereId", e.get("matiereId").asText(), "jour", e.get("jour").asText(), "heureDebut", e.get("heureDebut").asText(), "heureFin", e.get("heureFin").asText(),
                    "coefficient", e.get("coefficient"), "bareme", e.get("bareme"), "correcteurId", e.get("matiereId").asText().equals(maths) ? prof : autre));
            dto.put("niveauId", e.get("niveauId").isNull() ? null : e.get("niveauId").asText());
            corps(200, PUT, s + "/epreuves/" + e.get("id").asText(), direction, dto);
        }
        corps(200, POST, s + "/annoncer", direction, null);
        assertThat(messages(parent)).anyMatch(m -> m.startsWith("Programme : "));
        assertThat(messages(loginDe(prof))).anyMatch(m -> m.startsWith("Programme : "));
        assertThat(pdf(GET, s + "/salles/pdf", direction)).contains("Camara0");
        assertThat(pdf(GET, s + "/programme/pdf", direction)).contains("Maths");
        assertThat(pdf(GET, s + "/codes/pdf", direction)).contains("Sow1");
        assertThat(pdf(GET, "/api/examens/epreuves/" + e1 + "/presences/pdf", direction)).contains("Sow1");
        JsonNode famille = corps(200, GET, "/api/espace-eleve/examens/" + eleves.get(0), parent, null).get(0);
        assertThat(famille.get("salle").asText()).startsWith("Salle");
        assertThat(famille.get("moyenne").isNull()).isTrue();

        // Chacun corrige ses copies, sans voir de nom.
        for (String login : List.of(loginDe(prof), loginDe(autre))) {
            String epreuve = corps(200, GET, "/api/mes-examens", login, null).get("corrections").get(0).get("epreuveId").asText();
            String brut = texte(200, GET, "/api/mes-examens/copies/" + epreuve, login, null);
            assertThat(brut).doesNotContain("Camara").doesNotContain("Sow");
            texte(409, POST, "/api/mes-examens/copies/" + epreuve + "/rendre", login, null);
            List<Map<String, Object>> notes = new ArrayList<>();
            int n = 8;
            for (JsonNode c : json.readTree(brut).get("copies")) {
                notes.add(Map.of("code", c.get("code").asText(), "valeur", n++, "absent", false));
            }
            texte(409, PUT, "/api/mes-examens/copies/" + epreuve, login, Map.of("copies", List.of(Map.of("code", notes.get(0).get("code"), "valeur", 21, "absent", false))));
            corps(200, PUT, "/api/mes-examens/copies/" + epreuve, login, Map.of("copies", notes));
            appel(204, POST, "/api/mes-examens/copies/" + epreuve + "/rendre", login, null);
            texte(409, PUT, "/api/mes-examens/copies/" + epreuve, login, Map.of("copies", notes));
        }
        // Un enseignant ne voit pas les copies d'un autre.
        String deMaths = corps(200, GET, "/api/mes-examens", loginDe(prof), null).get("corrections").get(0).get("epreuveId").asText();
        assertThat(appel(404, GET, "/api/mes-examens/copies/" + deMaths, loginDe(autre), null)).isNotNull();

        assertThat(corps(200, GET, s + "/resultats", direction, null).toString()).doesNotContain("Camara0");
        JsonNode r = corps(200, POST, s + "/lever-anonymat", direction, null);
        assertThat(r.get("candidats")).hasSize(6);
        assertThat(r.get("matieres").get(0).get("moyenne").asDouble()).isEqualTo(10.5);
        assertThat(r.get("matieres").get(0).get("reussite").asDouble()).isBetween(66.0, 67.0);
        assertThat(appel(200, GET, s + "/resultats/excel", direction, null).getContentAsByteArray()).startsWith('P', 'K');
        assertThat(corps(200, GET, "/api/espace-eleve/examens/" + eleves.get(0), parent, null).get(0).get("moyenne").isNull()).isFalse();
        texte(409, PUT, "/api/examens/epreuves/" + e1 + "/copies", direction, Map.of("copies", List.of(Map.of("code", "AAAA", "valeur", 1, "absent", false))));
    }

    @Test
    void deuxNiveauxDansLaMemeSalleOntLeMemeSurveillant() throws Exception {
        String septieme = classe("7e A", 40), maths = matiere("Maths", 5);
        niveau = niveau("8e année", 8);
        String huitieme = classe("8e A", 40);
        jdbc.update("INSERT INTO matiere_niveau (id, matiere_id, niveau_id, coefficient, volume_horaire_hebdo, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 2, 5, ?::uuid)", maths, niveau, ecole);
        eleve(septieme, "Camara", "Ali", "M");
        eleve(huitieme, "Sow", "Ina", "F");
        String prof = enseignant("Moussa", "Koné"), s = "/api/examens/" + creer(saisie("COMPOSITION", lundi(), null, septieme, huitieme));
        assertThat(corps(200, POST, s + "/epreuves/proposer", direction, Map.of("premierJour", lundi(), "plages", List.of(Map.of("debut", "08:00", "fin", "10:00")))).get("epreuves")).hasSize(2);
        corps(200, POST, s + "/salles", direction, Map.of("salles", List.of(salle("Salle 1", 10, "STANDARD")), "melanger", true));
        JsonNode p = corps(200, POST, s + "/surveillants/proposer", direction, Map.of("parSalle", 1));
        for (JsonNode e : p.get("epreuves")) {
            assertThat(e.get("salles").get(0).get("surveillants").get(0).get("enseignantId").asText()).isEqualTo(prof);
        }
        assertThat(p.get("conflits")).isEmpty();
        assertThat(p.get("manques")).isEmpty();
    }
}
