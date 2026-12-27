package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tableau de bord de l'enseignant : ses cours, ses groupes et ses chiffres. */
class AccueilEnseignantApiTest extends PlanningTestBase {

    private static final String ACCUEIL = API + "/mon-accueil";

    @Test
    void montreSesCoursSesGroupesEtSesEtudiants() throws Exception {
        etudiant("P-0002", "Bah", "Issa", null);
        JsonNode a = lire(jetonDe("keita.planning"), get(ACCUEIL));
        assertThat(a.get("groupes").asInt()).isEqualTo(1);
        assertThat(a.get("etudiants").asInt()).isEqualTo(2);
        assertThat(a.at("/cours")).hasSize(1);
        assertThat(a.at("/cours/0/intitule").asText()).isEqualTo("Algorithmique");
        assertThat(a.at("/cours/0/groupes/0").asText()).isEqualTo("CM1");
        assertThat(a.at("/cours/0/presence").isNull()).isTrue();
        assertThat(a.at("/cours/0/moyenne").isNull()).isTrue();
        assertThat(a.get("prochaines")).isEmpty();
    }

    @Test
    void compteLesHeuresLesPresencesEtLesNotes() throws Exception {
        UUID issa = etudiant("P-0002", "Bah", "Issa", null);
        UUID faite = seance(keita, cm, LocalDate.now().minusDays(3).atTime(8, 0), grande);
        seance(keita, cm, LocalDate.now().minusDays(2).atTime(8, 0), grande);
        seance(keita, cm, LocalDate.now().plusDays(2).atTime(8, 0), grande);
        // Celle d'une collègue n'entre pas dans ses chiffres.
        seance(diarra, td1, LocalDate.now().minusDays(2).atTime(8, 0), petite);
        jdbc.update("INSERT INTO univ_appel (seance_id, etablissement_id, version, fait_le) VALUES (?, ?, 1, now())", faite, UNIVERSITE);
        presence(faite, inscriptionAwa, "PRESENT");
        presence(faite, issa, "ABSENT");
        UUID epreuve = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_evaluation (id, etablissement_id, annee_id, ec_id, ec_code, type, intitule, date_epreuve, poids, bareme) VALUES (?, ?, ?, ?, 'ECUE1', 'DEVOIR', 'Devoir', ?, 100, 40)",
                epreuve, UNIVERSITE, annee, ec, LocalDate.now().minusDays(1));
        jdbc.update("INSERT INTO univ_note (etablissement_id, evaluation_id, inscription_id, etat, valeur, version, saisie_le) VALUES (?, ?, ?, 'NOTE', 25, 1, now())", UNIVERSITE, epreuve, inscriptionAwa);

        JsonNode a = lire(jetonDe("keita.planning"), get(ACCUEIL));
        JsonNode c = a.at("/cours/0");
        assertThat(c.get("minutesFaites").asInt()).isEqualTo(240);
        assertThat(c.get("minutesPrevues").asInt()).isEqualTo(360);
        assertThat(c.get("seances").asInt()).isEqualTo(2);
        assertThat(c.get("remplies").asInt()).isZero();
        assertThat(c.get("sansAppel").asInt()).isEqualTo(1);
        assertThat(c.get("presence").asInt()).isEqualTo(50);
        assertThat(c.get("moyenne").decimalValue()).isEqualByComparingTo("12.5");
        assertThat(c.get("notesSaisies").asInt()).isEqualTo(1);
        assertThat(c.get("notesAttendues").asInt()).isEqualTo(2);
        assertThat(a.get("prochaines")).hasSize(1);
    }

    @Test
    void estReserveALEnseignant() throws Exception {
        appeler(scolarite, get(ACCUEIL), null).andExpect(status().isForbidden());
        appeler(jetonDe("awa.planning"), get(ACCUEIL), null).andExpect(status().isForbidden());
    }

    private UUID seance(UUID enseignant, UUID groupe, LocalDateTime debut, UUID salle) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_seance (id, etablissement_id, annee_id, ec_id, enseignant_id, salle_id, type, debut, fin, publiee) VALUES (?, ?, ?, ?, ?, ?, 'CM', ?, ?, true)",
                id, UNIVERSITE, annee, ec, enseignant, salle, debut, debut.plusHours(2));
        return id;
    }

    private void presence(UUID seance, UUID inscription, String statut) {
        jdbc.update("INSERT INTO univ_presence (etablissement_id, seance_id, inscription_id, statut, saisie_le) VALUES (?, ?, ?, ?, now())", UNIVERSITE, seance, inscription, statut);
    }
}
