package com.gestionscolaire.personnel;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PER-01 à PER-05, automatisme 17. */
class PersonnelEcoleTest extends EcoleNeuveTest {

    private static final String P = "/api/personnel";
    /** Deux lundis du mois passé. */
    private static final LocalDate LUNDI = LocalDate.now().minusMonths(1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)), SUIVANT = LUNDI.plusDays(7);
    private static final String MOIS = YearMonth.from(LUNDI).toString();

    @Autowired private HeuresPersonnel heures;
    @Autowired private ContratsPersonnel contrats;

    private String a, b, maths, moussa, sira, responsable, econome, coursA, coursB, salle, edt;

    @BeforeEach
    void uneEcole() {
        a = classe("7e A", 45);
        b = classe("7e B", 45);
        maths = matiere("Mathématiques", 4);
        salle = salle("Salle 1", 45, null);
        moussa = enseignant("Moussa", "Diarra");
        sira = enseignant("Sira", "Coulibaly");
        jdbc.update("UPDATE enseignant SET type_personnel = 'VACATAIRE' WHERE id = ?::uuid", moussa);
        jdbc.update("UPDATE enseignant SET type_personnel = 'FONCTIONNAIRE' WHERE id = ?::uuid", sira);
        affecter(moussa, a, maths, 4);
        affecter(moussa, b, maths, 4);
        responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Ali", "Keïta");
        econome = compte("ECONOME", "Issa", "Touré");
        edt = id();
        jdbc.update("INSERT INTO emploi_du_temps (id, annee_scolaire_id, version, statut, date_effet, cree_le, publie_le, etablissement_id) VALUES (?::uuid, ?::uuid, 1, 'PUBLIE', ?, now(), now(), ?::uuid)", edt, annee, LUNDI, ecole);
        coursA = cours(a, 8, null);
        coursB = cours(b, 10, null);
    }

    private String cours(String classe, int heure, String groupe) {
        String id = id();
        jdbc.update("INSERT INTO creneau_edt (id, classe_id, matiere_id, enseignant_id, salle_id, jour_semaine, heure_debut, heure_fin, annee_scolaire_id, emploi_du_temps_id, code_regroupement, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, 'LUNDI', ?, ?, ?::uuid, ?::uuid, ?, ?::uuid)", id, classe, maths, moussa, salle, LocalTime.of(heure, 0), LocalTime.of(heure + 2, 0), annee, edt, groupe, ecole);
        return id;
    }

    private void appelFait(String classe, String creneau, LocalDate jour) {
        jdbc.update("INSERT INTO appel_classe (id, classe_id, creneau_id, date_appel, demi_journee, statut, version, fait_le, recu_le, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?, 'MATIN', 'FAIT', 1, now(), now(), ?::uuid)", classe, creneau, jour, ecole);
    }

    private void nuit(Runnable tache) {
        TenantContext.set(UUID.fromString(ecole));
        try {
            tache.run();
        } finally {
            TenantContext.clear();
        }
    }

    private double du(String colonne) throws Exception {
        JsonNode mois = corps(200, GET, P + "/heures?mois=" + MOIS, responsable, null);
        return mois.isEmpty() ? 0 : mois.get(0).get(colonne).asDouble();
    }

    @Test
    void seulsLesCoursAvecAppelSontComptesEtUneHeureValideeNeBougePlus() throws Exception {
        appelFait(a, coursA, LUNDI);
        appelFait(a, coursA, SUIVANT);
        appelFait(b, coursB, SUIVANT);
        nuit(() -> heures.relever(LUNDI, SUIVANT));
        nuit(() -> heures.relever(LUNDI, SUIVANT));
        assertThat(du("aValider")).isEqualTo(6);

        JsonNode detail = corps(200, GET, P + "/heures/" + moussa + "?mois=" + MOIS, econome, null);
        assertThat(detail.get("heures")).hasSize(3);
        assertThat(detail.get("sansAppel").get(0).get("date").asText()).isEqualTo(LUNDI.toString());
        assertThat(detail.get("sansAppel").get(0).get("cours").asText()).isEqualTo("7e B, Mathématiques");

        // L'enseignant conteste une heure ; elle n'est pas validée avec les autres.
        String login = loginDe(moussa), contestee = detail.get("heures").get(0).get("id").asText();
        assertThat(corps(200, GET, "/api/mon-dossier/heures?mois=" + MOIS, login, null).get("heures")).hasSize(3);
        texte(404, POST, "/api/mon-dossier/heures/" + contestee + "/contester", loginDe(sira), Map.of("motif", "x"));
        appel(204, POST, "/api/mon-dossier/heures/" + contestee + "/contester", login, Map.of("motif", "J'ai fait trois heures"));
        assertThat(messages(responsable)).singleElement().asString().contains("contestée", "trois heures");
        texte(403, POST, P + "/heures/valider", econome, Map.of("mois", MOIS, "enseignants", List.of(moussa)));
        texte(409, GET, P + "/heures/etat/pdf?mois=" + MOIS + "&vacataires=true", econome, null);
        corps(200, POST, P + "/heures/valider", responsable, Map.of("mois", MOIS, "enseignants", List.of(moussa)));
        assertThat(du("validees")).isEqualTo(4);
        assertThat(du("contestees")).isEqualTo(2);
        texte(409, PUT, P + "/heures/" + contestee, responsable, Map.of("statut", "ECARTEE"));
        appel(204, PUT, P + "/heures/" + contestee, responsable, Map.of("statut", "VALIDEE", "duree", 3));
        texte(409, POST, "/api/mon-dossier/heures/" + contestee + "/contester", login, Map.of("motif", "x"));

        // Les appels disparaissent ensuite : rien ne change pour ce qui est validé.
        jdbc.update("DELETE FROM appel_classe WHERE etablissement_id = ?::uuid", ecole);
        nuit(() -> heures.relever(LUNDI, SUIVANT));
        assertThat(du("validees")).isEqualTo(7);
        assertThat(pdf(GET, P + "/heures/etat/pdf?mois=" + MOIS + "&vacataires=true", econome)).contains("École Neuve", "Moussa Diarra", "Vacataire", "7 h");
        assertThat(appel(200, GET, P + "/heures/etat/excel?mois=" + MOIS + "&vacataires=true", econome, null).getContentAsByteArray()).isNotEmpty();
    }

    @Test
    void lesClassesReuniesComptentUneFoisEtUneHeureSAjouteAvecUnMotif() throws Exception {
        String c = classe("7e C", 45), d = classe("7e D", 45), un = cours(c, 14, "EPS");
        cours(d, 14, "EPS");
        appelFait(c, un, LUNDI);
        nuit(() -> heures.relever(LUNDI, LUNDI));
        assertThat(du("aValider")).isEqualTo(2);
        assertThat(corps(200, GET, P + "/heures/" + moussa + "?mois=" + MOIS, responsable, null).get("heures").get(0).get("cours").asText()).startsWith("7e C + 7e D");
        Map<String, Object> ajout = Map.of("enseignantId", moussa, "date", LUNDI, "debut", "08:00", "fin", "10:00", "cours", "7e A", "motif", "Panne de réseau");
        appel(201, POST, P + "/heures", responsable, ajout);
        texte(409, POST, P + "/heures", responsable, ajout);
        // L'appel est annulé : seule l'heure ajoutée à la main reste.
        jdbc.update("DELETE FROM appel_classe WHERE etablissement_id = ?::uuid", ecole);
        nuit(() -> heures.relever(LUNDI, LUNDI));
        assertThat(du("aValider")).isEqualTo(2);
        nuit(heures::annoncerLeMois);
        assertThat(messages(responsable)).singleElement().asString().contains("1 vacataire a des heures à valider : 2 h");
        texte(403, GET, P + "/heures?mois=" + MOIS, loginDe(moussa), null);
    }

    @Test
    void uneAbsenceDeclareeAttendUneReponseEtEmpecheDeRemplacer() throws Exception {
        String login = loginDe(sira);
        LocalDate lundi = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        Map<String, Object> demande = Map.of("dateDebut", lundi, "dateFin", lundi.plusDays(1), "motif", "PERMISSION", "detail", "Mariage");
        appel(201, POST, "/api/mon-dossier/absences", login, demande);
        texte(409, POST, "/api/mon-dossier/absences", login, demande);
        assertThat(messages(responsable)).singleElement().asString().contains("Absence déclarée", "Sira Coulibaly");
        JsonNode a1 = corps(200, GET, P + "/absences?du=" + lundi + "&au=" + lundi, responsable, null).get(0);
        assertThat(a1.get("statut").asText()).isEqualTo("DECLAREE");
        String adresse = P + "/absences/" + a1.get("id").asText();
        texte(403, PUT, adresse, login, Map.of("accepter", true));
        texte(409, PUT, adresse, responsable, Map.of("accepter", false));
        appel(204, PUT, adresse, responsable, Map.of("accepter", true));
        assertThat(messages(login)).singleElement().asString().contains("acceptée");
        texte(409, DELETE, "/api/mon-dossier/absences/" + a1.get("id").asText(), login, null);
        appel(201, POST, P + "/absences", responsable, Map.of("enseignantId", moussa, "dateDebut", lundi, "dateFin", lundi, "motif", "MALADIE"));
        String remplacants = texte(200, GET, "/api/remplacements/cours?enseignantId=" + moussa + "&debut=" + lundi + "&fin=" + lundi, responsable, null);
        assertThat(remplacants).contains("7e A").doesNotContain("Sira");
    }

    @Test
    void lesContratsGardentLeurPapierEtPreviennentAvantLaFin() throws Exception {
        LocalDate jour = LocalDate.now();
        String dossier = P + "/dossiers/" + moussa;
        texte(409, POST, dossier + "/contrats", responsable, Map.of("type", "CDD", "dateDebut", jour.minusDays(90)));
        String contrat = json.readTree(texte(201, POST, dossier + "/contrats", responsable, Map.of("type", "CDD", "dateDebut", jour.minusDays(90), "dateFin", jour.plusDays(20)))).asText();
        texte(409, POST, dossier + "/contrats", responsable, Map.of("type", "CDI", "dateDebut", jour));
        texte(201, POST, dossier + "/pieces", responsable, Map.of("libelle", "Carte d'identité", "expireLe", jour.plusDays(300)));
        mvc.perform(multipart(P + "/dossiers/contrats/" + contrat + "/fichier").file(new MockMultipartFile("fichier", "contrat.pdf", "application/pdf", "<html>".getBytes())).header("Authorization", "Bearer " + jeton(responsable))).andExpect(status().is4xxClientError());
        mvc.perform(multipart(P + "/dossiers/contrats/" + contrat + "/fichier").file(new MockMultipartFile("fichier", "contrat.pdf", "application/pdf", "%PDF-1.4 essai".getBytes())).header("Authorization", "Bearer " + jeton(responsable))).andExpect(status().isNoContent());
        assertThat(corps(200, GET, dossier, responsable, null).get("contrats").get(0).get("nomFichier").asText()).isEqualTo("contrat.pdf");
        assertThat(texte(200, GET, "/api/mon-dossier/papiers/" + contrat, loginDe(moussa), null)).startsWith("%PDF");
        texte(404, GET, "/api/mon-dossier/papiers/" + contrat, loginDe(sira), null);
        texte(403, GET, dossier, econome, null);
        texte(403, GET, dossier, loginDe(moussa), null);

        assertThat(corps(200, GET, P + "/dossiers/echeances", responsable, null)).hasSize(1);
        nuit(contrats::rappeler);
        nuit(contrats::rappeler);
        assertThat(messages(responsable)).singleElement().asString().contains("contrat de Moussa Diarra");
        jdbc.update("UPDATE contrat_personnel SET date_fin = ? WHERE id = ?::uuid", jour.plusDays(5), contrat);
        nuit(contrats::rappeler);
        nuit(contrats::rappeler);
        assertThat(messages(responsable)).hasSize(2);
    }
}
