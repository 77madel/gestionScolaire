package com.gestionscolaire.viescolaire;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.messages.EnvoiMessagesFamilles;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** VIE-01 à VIE-06. */
class VieScolaireEcoleTest extends EcoleNeuveTest {

    private static final String D = "/api/incidents-discipline";
    private static final LocalDate JOUR = LocalDate.now();

    @Autowired private EnvoiMessagesFamilles envoi;

    private String a, b, maths, moussa, sira, ali, binta, famille, surveillante, responsable, trimestre;

    @BeforeEach
    void uneEcole() {
        a = classe("7e A", 45);
        b = classe("7e B", 45);
        maths = matiere("Mathématiques", 4);
        moussa = enseignant("Moussa", "Diarra");
        sira = enseignant("Sira", "Coulibaly");
        affecter(moussa, a, maths, 4);
        ali = eleve(a, "Traoré", "Ali", "M");
        binta = eleve(b, "Keïta", "Binta", "F");
        famille = parent(ali);
        surveillante = compte("SURVEILLANCE", "Oumou", "Keïta");
        responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Issa", "Ba");
        trimestre = id();
        jdbc.update("INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, etablissement_id) VALUES (?::uuid, 'Trimestre 1', ?::uuid, ?, ?, ?, ?::uuid)", trimestre, annee, debutAnnee, JOUR.plusDays(40), JOUR.plusDays(40), ecole);
    }

    private String fait(String login, String eleve, String type, boolean informer) throws Exception {
        return json.readTree(texte(201, POST, D, login, Map.of("eleveId", eleve, "date", JOUR, "type", type, "motif", "Bagarre dans la cour", "description", "Vu par Sira", "informer", informer))).asText();
    }

    private List<String> recus() {
        envoi.envoyer();
        return messages(famille);
    }

    @Test
    void laFamilleNApprendQueCeQuiEstDecide() throws Exception {
        texte(403, POST, D, loginDe(sira), Map.of("eleveId", ali, "date", JOUR, "type", "INCIDENT", "motif", "x", "informer", true));
        String incident = fait(loginDe(moussa), ali, "INCIDENT", true);
        fait(surveillante, binta, "INCIDENT", false);
        assertThat(recus()).isEmpty();
        assertThat(messages(surveillante)).singleElement().asString().contains("Un incident à examiner", "Moussa Diarra");
        String dates = D + "?du=" + JOUR.minusDays(5) + "&au=" + JOUR;
        assertThat(corps(200, GET, dates, surveillante, null)).hasSize(2);
        assertThat(corps(200, GET, dates, loginDe(moussa), null)).hasSize(1);
        assertThat(corps(200, GET, "/api/espace-eleve/vie-scolaire/" + ali, famille, null).get("faits")).isEmpty();
        texte(403, GET, "/api/espace-eleve/vie-scolaire/" + binta, famille, null);
        texte(403, GET, D + "/eleve/" + ali, famille, null);
        texte(403, POST, D + "/" + incident + "/examiner", loginDe(moussa), Map.of("statut", "TRAITE", "informer", true));

        appel(204, POST, D + "/" + incident + "/examiner", surveillante, Map.of("statut", "TRAITE", "informer", true));
        appel(204, POST, D + "/" + incident + "/examiner", surveillante, Map.of("statut", "TRAITE", "informer", true));
        assertThat(recus()).singleElement().asString().contains("Incident à l'école", "Ali Traoré", "Bagarre");

        // L'exclusion attend la direction ; la famille ne la voit pas avant.
        texte(409, POST, D + "/" + incident + "/sanctions", surveillante, Map.of("type", "EXCLUSION_TEMPORAIRE", "dateDebut", JOUR, "informer", true));
        String exclusion = json.readTree(texte(201, POST, D + "/" + incident + "/sanctions", surveillante, Map.of("type", "EXCLUSION_TEMPORAIRE", "dateDebut", JOUR.plusDays(1), "dateFin", JOUR.plusDays(3), "informer", true))).asText();
        assertThat(messages(direction)).anyMatch(m -> m.contains("Une sanction à valider"));
        JsonNode vue = corps(200, GET, "/api/espace-eleve/vie-scolaire/" + ali, famille, null).get("faits").get(0);
        assertThat(vue.get("sanctions")).isEmpty();
        assertThat(vue.get("auteur").isNull() && vue.get("description").isNull()).isTrue();
        texte(403, POST, D + "/sanctions/" + exclusion + "/repondre", surveillante, Map.of("accepter", true, "informer", true));
        appel(204, POST, D + "/sanctions/" + exclusion + "/repondre", direction, Map.of("accepter", true, "informer", true));
        assertThat(recus()).hasSize(2).last().asString().contains("exclusion temporaire du");
        assertThat(corps(200, GET, "/api/espace-eleve/vie-scolaire/" + ali, famille, null).get("faits").get(0).get("sanctions")).hasSize(1);
        texte(403, DELETE, D + "/sanctions/" + exclusion, surveillante, null);
        texte(409, DELETE, D + "/" + incident, surveillante, null);

        // Une retenue se décide sans la direction, sauf réglage contraire.
        texte(201, POST, D + "/" + incident + "/sanctions", surveillante, Map.of("type", "RETENUE", "dateDebut", JOUR, "informer", false));
        Map<String, Object> reglage = new HashMap<>(Map.of("incidentsConseil", 2, "sanctionsParDirection", true, "alerteContratJours", 30));
        texte(403, PUT, "/api/reglage-vie-scolaire", surveillante, reglage);
        texte(200, PUT, "/api/reglage-vie-scolaire", direction, reglage);
        String avertissement = json.readTree(texte(201, POST, D + "/" + incident + "/sanctions", surveillante, Map.of("type", "AVERTISSEMENT", "dateDebut", JOUR, "informer", false))).asText();
        appel(204, POST, D + "/sanctions/" + avertissement + "/repondre", direction, Map.of("accepter", false, "informer", false));
        assertThat(messages(surveillante)).last().asString().contains("Sanction refusée");

        // Conseil de discipline : au seuil de l'école, sans compter les félicitations ni les faits classés.
        fait(surveillante, ali, "FELICITATION", true);
        assertThat(recus()).last().asString().contains("félicité(e)");
        assertThat(corps(200, GET, D + "/conseil", responsable, null)).isEmpty();
        fait(surveillante, ali, "INCIDENT", false);
        JsonNode conseil = corps(200, GET, D + "/conseil", responsable, null);
        assertThat(conseil).hasSize(1);
        assertThat(conseil.get(0).get("incidents").asInt()).isEqualTo(2);
        assertThat(appel(200, GET, D + "/conseil/excel", direction, null).getContentAsByteArray()).isNotEmpty();
    }

    @Test
    void unSignalementNEstLuQueParLaPersonneDesignee() throws Exception {
        assertThat(texte(409, POST, "/api/signalements", famille, Map.of("contenu", "Mon enfant est menacé", "avecMonNom", false))).contains("désigné");
        String referent = jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", String.class, surveillante);
        String parent = jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", String.class, famille);
        texte(409, PUT, "/api/reglage-vie-scolaire", direction, Map.of("referentId", parent, "incidentsConseil", 3, "sanctionsParDirection", false, "alerteContratJours", 30));
        texte(200, PUT, "/api/reglage-vie-scolaire", direction, Map.of("referentId", referent, "incidentsConseil", 3, "sanctionsParDirection", false, "alerteContratJours", 30));
        JsonNode accueil = corps(200, GET, "/api/signalements", famille, null);
        assertThat(accueil.get("personne").asText()).isEqualTo("Oumou Keïta");
        assertThat(accueil.get("destinataire").asBoolean()).isFalse();
        appel(201, POST, "/api/signalements", famille, Map.of("contenu", "Mon enfant est menacé", "avecMonNom", false));
        appel(201, POST, "/api/signalements", loginDe(moussa), Map.of("contenu", "Un élève est frappé", "avecMonNom", true));

        assertThat(corps(200, GET, "/api/signalements/recus", direction, null)).isEmpty();
        assertThat(corps(200, GET, "/api/signalements/recus", famille, null)).isEmpty();
        JsonNode recus = corps(200, GET, "/api/signalements/recus", surveillante, null);
        assertThat(recus.findValuesAsText("contenu")).containsExactlyInAnyOrder("Mon enfant est menacé", "De Moussa Diarra :\nUn élève est frappé");
        String id = recus.get(0).get("id").asText();
        texte(404, PUT, "/api/signalements/" + id, direction, Map.of("statut", "CLOS"));
        appel(204, PUT, "/api/signalements/" + id, surveillante, Map.of("statut", "CLOS", "suivi", "Famille rencontrée"));
        // Rien de lisible dans la base, ni qui a signalé.
        assertThat(jdbc.queryForList("SELECT contenu || coalesce(suivi, '') FROM signalement WHERE etablissement_id = ?::uuid", String.class, ecole)).noneMatch(c -> c.contains("menacé") || c.contains("Moussa") || c.contains("rencontrée"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_audit WHERE etablissement_id = ?::uuid AND (entite_concernee ILIKE '%signalement%' OR action ILIKE '%SIGNALEMENT%')", Integer.class, ecole)).isZero();
        appel(201, POST, "/api/signalements", famille, Map.of("contenu", "Encore une menace", "avecMonNom", false));
        appel(201, POST, "/api/signalements", famille, Map.of("contenu", "Encore une menace", "avecMonNom", false));
        assertThat(texte(409, POST, "/api/signalements", famille, Map.of("contenu", "Encore une menace", "avecMonNom", false))).contains("3 signalements");
    }

    @Test
    void leCahierDeTextesSuitLeProgramme() throws Exception {
        String login = loginDe(moussa);
        Map<String, Object> lecon = new HashMap<>(Map.of("classeId", a, "matiereId", maths, "date", JOUR, "contenu", "Les fractions", "devoirs", "Exercice 4", "devoirsPourLe", JOUR.plusDays(3), "avancement", 40));
        appel(204, PUT, "/api/mon-cahier", login, lecon);
        lecon.put("contenu", "Les fractions, suite");
        appel(204, PUT, "/api/mon-cahier", login, lecon);
        lecon.put("date", JOUR.plusDays(1));
        texte(400, PUT, "/api/mon-cahier", login, lecon);
        lecon.put("date", JOUR);
        lecon.put("classeId", b);
        texte(403, PUT, "/api/mon-cahier", login, lecon);
        JsonNode miens = corps(200, GET, "/api/mon-cahier?du=" + JOUR.minusDays(6) + "&au=" + JOUR, login, null);
        assertThat(miens).hasSize(1);
        assertThat(miens.get(0).get("lecon").get("contenu").asText()).isEqualTo("Les fractions, suite");
        assertThat(corps(200, GET, "/api/espace-eleve/cahier-de-textes/" + ali, famille, null).get(0).get("devoirs").asText()).isEqualTo("Exercice 4");
        texte(403, GET, "/api/espace-eleve/cahier-de-textes/" + binta, famille, null);

        JsonNode ligne = corps(200, GET, "/api/cahier-de-textes/suivi", responsable, null).get(0);
        assertThat(ligne.get("avancement").asInt()).isEqualTo(40);
        assertThat(ligne.get("prevu").asInt()).isEqualTo(60 * 100 / 260);
        texte(204, PUT, "/api/cahier-de-textes/progression", responsable, Map.of("niveauId", niveau, "matiereId", maths, "periodes", List.of(Map.of("periodeId", trimestre, "pourcentage", 50))));
        assertThat(corps(200, GET, "/api/cahier-de-textes/suivi", responsable, null).get(0).get("prevu").asInt()).isEqualTo(30);
        texte(403, GET, "/api/cahier-de-textes/suivi", surveillante, null);
        appel(204, DELETE, "/api/mon-cahier/" + miens.get(0).get("lecon").get("id").asText(), login, null);
        assertThat(corps(200, GET, "/api/cahier-de-textes?classeId=" + a + "&du=" + JOUR + "&au=" + JOUR, responsable, null)).isEmpty();
    }

    @Test
    void lesBilletsEtLesManuelsSuiventLEleve() throws Exception {
        texte(409, POST, "/api/billets", surveillante, Map.of("eleveId", ali, "type", "SORTIE"));
        assertThat(corps(200, GET, "/api/manuels/classes/" + a, surveillante, null).findValuesAsText("nom")).containsExactly("Traoré Ali");
        String billet = json.readTree(texte(201, POST, "/api/billets", surveillante, Map.of("eleveId", ali, "type", "SORTIE", "motif", "Part avec sa mère"))).asText();
        assertThat(pdf(GET, "/api/billets/" + billet + "/pdf", surveillante)).contains("Billet de sortie", "Ali Traoré, 7e A", "Part avec sa mère");
        assertThat(corps(200, GET, "/api/billets?jour=" + JOUR, surveillante, null)).hasSize(1);
        texte(403, POST, "/api/billets", loginDe(moussa), Map.of("eleveId", ali, "type", "RETARD"));

        Map<String, Object> pret = Map.of("titre", "Maths 7e", "retourPrevu", JOUR.plusDays(90), "exemplaires", List.of(Map.of("eleveId", ali, "numero", "12"), Map.of("eleveId", binta, "numero", "13")));
        appel(201, POST, "/api/manuels", surveillante, pret);
        assertThat(texte(409, POST, "/api/manuels", surveillante, pret)).contains("exemplaire 12");
        JsonNode prets = corps(200, GET, "/api/manuels", surveillante, null);
        assertThat(prets).hasSize(2);
        JsonNode vue = corps(200, GET, "/api/espace-eleve/vie-scolaire/" + ali, famille, null);
        assertThat(vue.get("manuels").get(0).get("titre").asText()).isEqualTo("Maths 7e");
        assertThat(vue.get("billets")).hasSize(1);
        appel(204, POST, "/api/manuels/retours", surveillante, Map.of("prets", List.of(prets.get(0).get("id").asText()), "etat", "Bon état"));
        assertThat(corps(200, GET, "/api/manuels", surveillante, null)).hasSize(1);
        texte(409, POST, "/api/manuels/retours", surveillante, Map.of("prets", List.of(prets.get(0).get("id").asText())));
    }
}
