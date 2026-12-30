package com.gestionscolaire.viescolaire;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Pointage à l'entrée avec la carte (CRT-10). */
class EntreesTest extends EcoleNeuveTest {

    private static final String E = "/api/entrees";
    private static final LocalDate JOUR = LocalDate.now();

    private String classe, awa, bakary, surveillante;

    @BeforeEach
    void uneCarte() {
        classe = classe("7e A", 45);
        awa = eleve(classe, "Cissé", "Aïcha", "F");
        bakary = eleve(classe, "Traoré", "Bakary", "M");
        surveillante = compte("SURVEILLANCE", "Fatou", "Koné");
    }

    private String carte(String eleve, LocalDate validite) {
        String code = id();
        jdbc.update("INSERT INTO carte_eleve (id, eleve_id, annee_scolaire_id, numero_version, qr_code_valeur, date_edition, date_validite, statut, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 1, ?, now(), ?, 'ACTIVE', ?::uuid)",
                eleve, annee, code, validite, ecole);
        return code;
    }

    @Test
    void laCarteNoteUneSeuleEntreeParJour() throws Exception {
        String code = carte(awa, JOUR.plusDays(30));
        JsonNode lue = corps(200, POST, E, surveillante, Map.of("code", "https://doniso.ml/#/controle-carte/" + code + "\n"));
        assertThat(lue.get("prenom").asText()).isEqualTo("Aïcha");
        assertThat(lue.get("classe").asText()).isEqualTo("7e A");
        assertThat(lue.get("deja").asBoolean()).isFalse();
        jdbc.update("UPDATE pointage_entree SET heure = '07:41' WHERE eleve_id = ?::uuid", awa);
        lue = corps(200, POST, E, surveillante, Map.of("code", code));
        assertThat(lue.get("deja").asBoolean()).isTrue();
        assertThat(lue.get("heure").asText()).startsWith("07:41");
        corps(200, POST, E + "/" + bakary, surveillante, null);

        JsonNode jour = corps(200, GET, E + "?jour=" + JOUR, surveillante, null);
        assertThat(jour.get("entrees")).hasSize(2);
        assertThat(jour.get("attendus").asInt()).isEqualTo(2);
        texte(204, DELETE, E + "/" + bakary, surveillante, null);
        assertThat(corps(200, GET, E + "?jour=" + JOUR, surveillante, null).get("entrees")).hasSize(1);
    }

    @Test
    void uneCarteQuiNeVautPlusRienNeNoteRien() throws Exception {
        JsonNode lue = corps(200, POST, E, surveillante, Map.of("code", carte(awa, JOUR.minusDays(1))));
        assertThat(lue.get("refus").asText()).contains("plus valable");
        assertThat(corps(200, GET, E + "?jour=" + JOUR, surveillante, null).get("entrees")).isEmpty();
        texte(404, POST, E, surveillante, Map.of("code", "inconnue"));
        jdbc.update("UPDATE eleve SET statut_scolarite = 'SORTI' WHERE id = ?::uuid", bakary);
        texte(409, POST, E + "/" + bakary, surveillante, null);
    }

    @Test
    void leRetardEtLAppelSeComparentALEntree() throws Exception {
        String maths = matiere("Mathématiques", 4), moussa = enseignant("Moussa", "Diarra"), salle = salle("Salle 1", 45, null), edt = id(), tot = id(), tard = id();
        affecter(moussa, classe, maths, 4);
        jdbc.update("INSERT INTO emploi_du_temps (id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, etablissement_id) VALUES (?::uuid, ?::uuid, 1, 'PUBLIE', ?, now(), now(), ?::uuid)", edt, annee, JOUR, ecole);
        for (var c : Map.of(tot, 8, tard, 10).entrySet()) {
            jdbc.update("INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, jour_semaine, heure_debut, heure_fin, annee_scolaire_id, emploi_du_temps_id, etablissement_id) "
                    + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?, ?, ?::uuid, ?::uuid, ?::uuid)", c.getKey(), classe, maths, moussa, salle, JOUR.getDayOfWeek().getValue() > JourSemaine.values().length ? "LUNDI" : JourSemaine.values()[JOUR.getDayOfWeek().ordinal()].name(),
                    LocalTime.of(c.getValue(), 0), LocalTime.of(c.getValue() + 2, 0), annee, edt, ecole);
            jdbc.update("INSERT INTO absence (id, eleve_id, creneau_id, date, type, statut_justification, date_saisie, saisi_par_utilisateur_id, etablissement_id) SELECT gen_random_uuid(), ?::uuid, ?::uuid, ?, 'ABSENCE', 'NON_JUSTIFIE', now(), id, ?::uuid FROM utilisateur WHERE login = ?", awa, c.getKey(), JOUR, ecole, direction);
        }
        corps(200, POST, E + "/" + awa, surveillante, null);
        jdbc.update("UPDATE pointage_entree SET heure = '08:25' WHERE eleve_id = ?::uuid", awa);
        JsonNode jour = corps(200, GET, E + "?jour=" + JOUR, surveillante, null);
        // Le dimanche, il n'y a pas cours : pas de retard possible.
        assertThat(jour.get("entrees").get(0).get("retard").asInt()).isEqualTo(JOUR.getDayOfWeek().getValue() == 7 ? 0 : 25);
        // Absente à 8 h, c'est vrai ; à 10 h, elle était entrée.
        assertThat(jour.get("absents").findValuesAsText("cours")).containsExactly("Mathématiques à 10h00");
    }

    @Test
    void ilFautLeDroitDesBillets() throws Exception {
        for (String autre : List.of(compte("SECRETARIAT", "Mariam", "Ba"), compte("ECONOME", "Issa", "Touré"), loginDe(enseignant("Moussa", "Diarra")), parent(awa))) {
            texte(403, GET, E + "?jour=" + JOUR, autre, null);
            texte(403, POST, E, autre, Map.of("code", "x"));
        }
    }
}
