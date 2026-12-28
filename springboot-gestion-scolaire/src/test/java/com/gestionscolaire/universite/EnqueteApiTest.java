package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.service.EnqueteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.ArrayList;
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

class EnqueteApiTest extends PlanningTestBase {

    private static final String ENQUETES = API + "/enquetes";
    private static final String AVIS = API + "/mes-avis";

    @Autowired
    private EnqueteService service;

    private final List<UUID> comptes = new ArrayList<>();

    @AfterEach
    void retirerLesEtudiants() {
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        for (UUID compte : comptes) {
            jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compte);
            jdbc.update("DELETE FROM utilisateur WHERE id = ?", compte);
        }
    }

    @Test
    void lesReponsesNeSeLisentQuALaFinEtAuDelaDuMinimum() throws Exception {
        regler(3, 2, true);
        List<String> etudiants = new ArrayList<>(List.of(jetonDe("awa.planning"), compte("P-0002", "un"), compte("P-0003", "deux")));
        String id = enquete(JOUR, JOUR.plusDays(5));
        assertThat(notifications(compteAwa)).isEqualTo(1);
        // Awa évalue Keita pour le CM et Diarra pour le TD1.
        JsonNode mienne = lire(etudiants.get(0), get(AVIS)).get(0);
        assertThat(mienne.get("cours")).extracting(c -> c.get("enseignant").asText()).containsExactlyInAnyOrder("Oumar Keita", "Mariam Diarra");

        for (int i = 0; i < 3; i++) {
            repondre(etudiants.get(i), id, keita, i == 2 ? "Parlez plus fort." : null, i + 3, 4).andExpect(status().isNoContent());
        }
        assertThat(message(repondre(etudiants.get(0), id, keita, null, 1, 1).andExpect(status().isConflict()))).contains("déjà donné");
        repondre(etudiants.get(0), id, diarra, "Très bien.", 5, 5).andExpect(status().isNoContent());
        repondre(etudiants.get(1), id, diarra, null, 5).andExpect(status().isConflict());

        JsonNode ouverte = cours(resultats(direction, id), keita);
        assertThat(ouverte.get("reponses").asInt()).isEqualTo(3);
        assertThat(ouverte.get("attendues").asInt()).isEqualTo(3);
        assertThat(ouverte.get("questions").isNull() && ouverte.get("commentaires").isNull() && ouverte.get("moyenne").isNull()).isTrue();
        assertThat(lire(jetonDe("keita.planning"), get(API + "/avis-recus"))).isEmpty();
        appeler(responsable, delete(ENQUETES + "/" + id), null).andExpect(status().isConflict());

        appeler(responsable, post(ENQUETES + "/" + id + "/arreter"), null).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_enquete_participation", Integer.class)).isZero();
        JsonNode r = resultats(responsable, id);
        JsonNode k = cours(r, keita);
        assertThat(k.at("/questions/0/notes")).extracting(JsonNode::asInt).containsExactly(0, 0, 1, 1, 1);
        assertThat(k.at("/questions/0/moyenne").asDouble()).isEqualTo(4);
        assertThat(k.at("/commentaires/0/texte").asText()).isEqualTo("Parlez plus fort.");
        // Une seule réponse pour Diarra : on ne montre que le nombre.
        JsonNode d = cours(r, diarra);
        assertThat(d.get("reponses").asInt()).isEqualTo(1);
        assertThat(d.get("questions").isNull() && d.get("commentaires").isNull()).isTrue();

        assertThat(notifications(compteKeita)).isEqualTo(1);
        JsonNode recus = lire(jetonDe("keita.planning"), get(API + "/avis-recus"));
        assertThat(recus.at("/0/cours")).hasSize(1);
        repondre(etudiants.get(1), id, diarra, null, 5, 5).andExpect(status().isConflict());
        appeler(responsable, put(ENQUETES + "/" + id + "/fin"), Map.of("fin", JOUR.plusDays(9).toString())).andExpect(status().isConflict());

        String commentaire = k.at("/commentaires/0/id").asText();
        appeler(responsable, delete(ENQUETES + "/commentaires/" + commentaire), null).andExpect(status().isForbidden());
        appeler(direction, delete(ENQUETES + "/commentaires/" + commentaire), null).andExpect(status().isNoContent());
        assertThat(cours(resultats(direction, id), keita).get("commentaires")).isEmpty();
    }

    @Test
    void laBaseNeRelieJamaisUnEtudiantASaReponse() throws Exception {
        regler(3, 2, true);
        String id = enquete(JOUR, JOUR);
        repondre(jetonDe("awa.planning"), id, keita, "Merci", 5, 4).andExpect(status().isNoContent());
        repondre(compte("P-0002", "un"), id, keita, "Bof", 2, 2).andExpect(status().isNoContent());
        // Les tables de réponses n'ont ni étudiant, ni date.
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_name IN ('univ_enquete_compte', 'univ_enquete_commentaire') "
                + "AND (data_type LIKE 'timestamp%' OR column_name LIKE '%inscription%' OR column_name LIKE '%auteur%')", String.class)).isEmpty();
        // Toutes les réponses du cours portent la marque de la dernière écriture : rien ne distingue celles d'Awa.
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT x) FROM (SELECT xmin::text AS x FROM univ_enquete_compte UNION ALL SELECT xmin::text FROM univ_enquete_commentaire) t", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_audit WHERE id_entite = ? AND action LIKE '%AVIS%'", Integer.class, UUID.fromString(id))).isZero();
    }

    @Test
    void lEnqueteSuitSonCalendrier() throws Exception {
        String awa = jetonDe("awa.planning");
        appeler(responsable, post(ENQUETES), saisie(JOUR.minusDays(1), JOUR)).andExpect(status().isConflict());
        String id = enquete(JOUR.plusDays(2), JOUR.plusDays(9));
        assertThat(message(appeler(responsable, post(ENQUETES), saisie(JOUR.plusDays(9), JOUR.plusDays(12))).andExpect(status().isConflict()))).contains("Une autre enquête");
        assertThat(lire(awa, get(AVIS))).isEmpty();
        repondre(awa, id, keita, null, 1, 1, 1, 1, 1, 1, 1).andExpect(status().isConflict());
        suivre();
        assertThat(notifications(compteAwa)).isZero();

        jdbc.update("UPDATE univ_enquete SET debut = ?, fin = ?", JOUR.minusDays(3), JOUR.plusDays(1));
        suivre();
        suivre();
        suivre();
        assertThat(notifications(compteAwa)).isEqualTo(2);
        repondre(awa, id, keita, null, 1, 1, 1, 1, 1, 1, 1).andExpect(status().isNoContent());
        jdbc.update("UPDATE univ_enquete SET fin = ?", JOUR.minusDays(1));
        repondre(awa, id, diarra, null, 1, 1, 1, 1, 1, 1, 1).andExpect(status().isConflict());
        suivre();
        assertThat(lire(direction, get(ENQUETES + "?annee=" + annee)).at("/0/etat").asText()).isEqualTo("TERMINEE");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_enquete_participation", Integer.class)).isZero();
        assertThat(notifications(compteKeita)).as("trop peu de réponses").isZero();
    }

    @Test
    void chacunSonRole() throws Exception {
        String awa = jetonDe("awa.planning");
        String keitaConnecte = jetonDe("keita.planning");
        appeler(scolarite, get(ENQUETES + "?annee=" + annee), null).andExpect(status().isForbidden());
        appeler(keitaConnecte, get(ENQUETES + "?annee=" + annee), null).andExpect(status().isForbidden());
        appeler(awa, get(API + "/avis-recus"), null).andExpect(status().isForbidden());
        appeler(direction, get(AVIS), null).andExpect(status().isForbidden());
        appeler(responsable, put(ENQUETES + "/reglage"), Map.of("questions", List.of("Clair ?"), "minimum", 3, "commentaires", true)).andExpect(status().isForbidden());
        appeler(direction, put(ENQUETES + "/reglage"), Map.of("questions", List.of("Clair ?"), "minimum", 2, "commentaires", true)).andExpect(status().isBadRequest());
        assertThat(lire(responsable, get(ENQUETES + "/reglage")).get("questions")).hasSize(7);
        String id = enquete(JOUR, JOUR);
        appeler(responsable, delete(ENQUETES + "/" + id), null).andExpect(status().isNoContent());
    }

    private void regler(int minimum, int questions, boolean commentaires) throws Exception {
        List<String> textes = new ArrayList<>();
        for (int i = 1; i <= questions; i++) {
            textes.add("Question " + i);
        }
        appeler(direction, put(ENQUETES + "/reglage"), Map.of("questions", textes, "minimum", minimum, "commentaires", commentaires)).andExpect(status().isOk());
    }

    private Map<String, Object> saisie(LocalDate debut, LocalDate fin) {
        return Map.of("annee", annee, "titre", "Semestre 1", "semestre", 1, "debut", debut.toString(), "fin", fin.toString());
    }

    private String enquete(LocalDate debut, LocalDate fin) throws Exception {
        return lireCorps(appeler(responsable, post(ENQUETES), saisie(debut, fin)).andExpect(status().isCreated())).get("id").asText();
    }

    private String compte(String matricule, String login) throws Exception {
        UUID compte = UUID.randomUUID();
        comptes.add(compte);
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) VALUES (?, ?, 'Bah', 'Issa', ?, ?, 'ELEVE', true, now())",
                compte, UNIVERSITE, "enquete." + login, MOT_DE_PASSE);
        etudiant(matricule, "Bah", "Issa", compte);
        return jetonDe("enquete." + login);
    }

    private ResultActions repondre(String jeton, String id, UUID enseignant, String commentaire, Integer... notes) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("ecCode", "ECUE1", "enseignant", enseignant, "notes", List.of(notes)));
        dto.put("commentaire", commentaire);
        return appeler(jeton, post(AVIS + "/" + id), dto);
    }

    private JsonNode resultats(String jeton, String id) throws Exception {
        return lire(jeton, get(ENQUETES + "/" + id)).get("cours");
    }

    private static JsonNode cours(JsonNode cours, UUID enseignant) {
        for (JsonNode c : cours) {
            if (c.get("enseignantId").asText().equals(enseignant.toString())) {
                return c;
            }
        }
        throw new AssertionError("Cours absent");
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse).get("message").asText();
    }

    private void suivre() {
        TenantContext.set(UNIVERSITE);
        try {
            service.suivre();
        } finally {
            TenantContext.clear();
        }
    }
}
