package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Les huit règles des écoles corrigées d'après le cahier des charges V2, de bout en bout. */
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/ecole-c.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class ReglesEcoleV2Test extends BaseIntegrationTest {

    private static final String C = "ec0c0000-0000-0000-0000-0000000";
    private static final String ECOLE = C + "0e7ab", ANNEE = C + "a0001", CLASSE = C + "c0001", MATIERE = C + "0aa01";
    private static final String DIRECTION = "direction.c", ADJOINT = "adjoint.c", SECRETAIRE = "secretaire.c", MAITRE = "maitre.c";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    private final Map<String, String> jetons = new ConcurrentHashMap<>();

    @Test
    void lEmploiDuTempsNUtiliseQueLesSallesDeLEcole() throws Exception {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM salle WHERE etablissement_id <> ?::uuid", Long.class, ECOLE)).isPositive();
        JsonNode r = corps(200, HttpMethod.POST, "/api/creneaux-edt/generer?classeId=" + CLASSE + "&anneeScolaireId=" + ANNEE, DIRECTION,
                Map.of("jours", new String[]{"LUNDI", "MARDI"}, "heureDebutMatin", "08:00", "heureFinMatin", "12:00", "dureeCreneauMinutes", 60));
        assertThat(r.toString()).contains(C + "05a11");
    }

    @Test
    void uneMereDeDeuxElevesGardeUnSeulCompte() throws Exception {
        String premier = eleve(), second = eleve(), email = "fanta." + premier.substring(0, 8) + "@exemple.ml";
        for (String enfant : new String[]{premier, second}) {
            corps(201, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, Map.of("eleveId", enfant, "nom", "Traoré", "prenom", "Fanta",
                    "lienParente", "Mère", "telephone", "7" + Math.floorMod(premier.hashCode(), 10_000_000), "email", email, "tuteurPrincipal", true));
        }
        assertThat(comptes(email)).isZero();
        for (String enfant : new String[]{premier, second}) {
            appel(200, HttpMethod.POST, "/api/inscriptions/" + inscrire(201, enfant) + "/valider", DIRECTION, null);
        }
        assertThat(comptes(email)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM eleve_tuteur l JOIN tuteur t ON t.id = l.tuteur_id WHERE t.email = ?", Long.class, email)).isEqualTo(2);
    }

    @Test
    void lEmailDUnMembreDuPersonnelNeDevientPasUnCompteParent() throws Exception {
        jdbc.update("UPDATE utilisateur SET email = 'maitre@exemple.ml' WHERE login = ?", MAITRE);
        appel(409, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, Map.of("eleveId", eleve(), "nom", "Diarra", "prenom", "Moussa",
                "lienParente", "Père", "telephone", "70000001", "email", "maitre@exemple.ml", "tuteurPrincipal", true));
    }

    @Test
    void laCompositionCompteDeuxFoisLaNoteDeClasse() throws Exception {
        String eleve = eleve();
        note(eleve, "DEVOIR", 10);
        note(eleve, "DEVOIR", 10);
        assertThat(moyenne(eleve)).isEqualTo("10.00");
        note(eleve, "COMPOSITION", 16);
        assertThat(moyenne(eleve)).isEqualTo("14.00");
        inscrit(eleve);
        String bulletin = corps(201, HttpMethod.POST, "/api/bulletins/generer?eleveId=" + eleve + "&classeId=" + CLASSE + "&periodeId=" + periode(1), DIRECTION, null).get("id").asText();
        assertThat(jdbc.queryForObject("SELECT moyenne_matiere::text FROM bulletin_matiere WHERE bulletin_id = ?::uuid", String.class, bulletin)).isEqualTo("14.000000");
    }

    @Test
    void unDossierRefusePeutEtreSuiviDUnNouveau() throws Exception {
        String eleve = eleve();
        String premier = inscrire(201, eleve);
        inscrire(409, eleve);
        appel(200, HttpMethod.POST, "/api/inscriptions/" + premier + "/rejeter?motif=Pièces manquantes", DIRECTION, null);
        String second = inscrire(201, eleve);
        assertThat(jdbc.queryForObject("SELECT statut_dossier FROM eleve WHERE id = ?::uuid", String.class, eleve)).isEqualTo("EN_ATTENTE");
        inscrire(409, eleve);
        appel(409, HttpMethod.POST, "/api/inscriptions/" + premier + "/valider", DIRECTION, null);
        appel(200, HttpMethod.POST, "/api/inscriptions/" + second + "/valider", DIRECTION, null);
        appel(200, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, DIRECTION, null);
    }

    @Test
    void leConseilTrancheEntreNeufEtDix() throws Exception {
        JsonNode admis = proposer(0, "12.00", "11.00", "8.00");
        assertThat(admis.get("typeDecision").asText()).isEqualTo("PASSAGE");
        assertThat(admis.get("moyenneAnnuelle").asText()).isEqualTo("10.33");
        assertThat(proposer(0, null, "12.00", "9.00").get("moyenneAnnuelle").asText()).isEqualTo("10.5");

        JsonNode redouble = proposer(2, "8.00", "8.00", "9.00");
        assertThat(redouble.get("typeDecision").asText()).isEqualTo("REDOUBLEMENT");
        assertThat(redouble.get("alerteRedoublements").asBoolean()).isTrue();
        assertThat(redouble.get("aExaminer").asBoolean()).isFalse();

        JsonNode cas = proposer(0, "9.00", "9.50", "9.40");
        assertThat(cas.get("aExaminer").asBoolean()).isTrue();
        String valider = "/api/decisions-fin-annee/" + cas.get("id").asText() + "/valider?utilisateurValidateurId=" + C + "f0001";
        appel(409, HttpMethod.POST, valider + "&niveauValideId=" + C + "b0007", DIRECTION, null);
        JsonNode valide = corps(200, HttpMethod.POST, valider + "&typeDecision=PASSAGE&niveauValideId=" + C + "b0008", DIRECTION, null);
        assertThat(valide.get("typeDecision").asText()).isEqualTo("PASSAGE");
        assertThat(valide.get("niveauValideId").asText()).isEqualTo(C + "b0008");
    }

    @Test
    void laCarteNeMontreNiMatriculeNiNomAUnInconnu() throws Exception {
        String eleve = eleve();
        String matricule = jdbc.queryForObject("SELECT matricule FROM eleve WHERE id = ?::uuid", String.class, eleve);
        JsonNode carte = corps(200, HttpMethod.POST, "/api/inscriptions/" + inscrire(201, eleve) + "/valider", DIRECTION, null);
        String lien = carte.get("qrCodeValeur").asText();
        assertThat(lien).contains("/#/controle-carte/").doesNotContain(matricule);
        String code = lien.substring(lien.lastIndexOf('/') + 1);

        assertThat(texte(200, HttpMethod.GET, "/api/public/cartes-eleves/" + code, null, null)).isEqualTo("{\"valide\":true}");
        assertThat(texte(200, HttpMethod.GET, "/api/public/cartes-eleves/" + matricule, null, null)).isEqualTo("{\"valide\":false}");
        assertThat(corps(200, HttpMethod.GET, "/api/cartes-eleves/controle/" + code, MAITRE, null).get("classe").asText()).isEqualTo("7e A");
        appel(404, HttpMethod.GET, "/api/cartes-eleves/controle/" + code, "admin.lyceeb", null);
        appel(401, HttpMethod.GET, "/api/cartes-eleves/controle/" + code, null, null);

        // Une carte d'avant n'a plus de PDF : il est refait à la demande.
        jdbc.update("UPDATE carte_eleve SET fichier_pdf = NULL WHERE qr_code_valeur = ?", code);
        appel(200, HttpMethod.GET, "/api/cartes-eleves/" + carte.get("id").asText() + "/pdf", DIRECTION, null);
        appel(204, HttpMethod.POST, "/api/cartes-eleves/" + carte.get("id").asText() + "/annuler", DIRECTION, null);
        assertThat(texte(200, HttpMethod.GET, "/api/public/cartes-eleves/" + code, null, null)).isEqualTo("{\"valide\":false}");
    }

    @Test
    void unPaiementSAnnuleParUneAutrePersonneQueCelleQuiAEncaisse() throws Exception {
        String eleve = eleve();
        JsonNode paiement = corps(201, HttpMethod.POST, "/api/paiements-scolarite", DIRECTION, Map.of("eleveId", eleve, "anneeScolaireId", ANNEE,
                "type", "TRANCHE_SCOLARITE", "montant", 20000, "datePaiement", "2026-12-01", "mode", "ESPECES"));
        String adresse = "/api/paiements-scolarite/" + paiement.get("id").asText();
        assertThat(paiement.get("encaissePar").asText()).isEqualTo("Awa Sidibé");
        appel(403, HttpMethod.DELETE, adresse, DIRECTION, null);
        appel(409, HttpMethod.POST, adresse + "/annulation/accepter", ADJOINT, null);
        appel(400, HttpMethod.POST, adresse + "/annulation", SECRETAIRE, Map.of("motif", " "));
        appel(200, HttpMethod.POST, adresse + "/annulation", SECRETAIRE, Map.of("motif", "Mauvais élève"));
        assertThat(paye(eleve)).isEqualTo(20000);
        appel(403, HttpMethod.POST, adresse + "/annulation/accepter", SECRETAIRE, null);
        assertThat(texte(409, HttpMethod.POST, adresse + "/annulation/accepter", DIRECTION, null)).contains("encaissé");
        JsonNode annule = corps(200, HttpMethod.POST, adresse + "/annulation/accepter", ADJOINT, null);
        assertThat(annule.get("numeroRecu").asText()).isEqualTo(paiement.get("numeroRecu").asText());
        assertThat(paye(eleve)).isZero();
        try (PDDocument recu = PDDocument.load(appel(200, HttpMethod.GET, adresse + "/recu/pdf", SECRETAIRE, null).getContentAsByteArray())) {
            assertThat(new PDFTextStripper().getText(recu)).contains("ANNULÉ LE").contains("Awa Sidibé");
        }
    }

    @Test
    void seuleLaDirectionPublieUnBulletin() throws Exception {
        String eleve = eleve();
        inscrit(eleve);
        String bulletin = bulletin(eleve, 1, "12.00");
        appel(403, HttpMethod.POST, "/api/bulletins/" + bulletin + "/publier", MAITRE, null);
        appel(403, HttpMethod.POST, "/api/bulletins/" + bulletin + "/nouvelle-version", MAITRE, null);
        appel(403, HttpMethod.DELETE, "/api/bulletins/" + bulletin, MAITRE, null);
        appel(200, HttpMethod.POST, "/api/bulletins/" + bulletin + "/publier", DIRECTION, null);
        appel(409, HttpMethod.DELETE, "/api/bulletins/" + bulletin, DIRECTION, null);
    }

    // --- Données ---

    private long comptes(String email) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM tuteur WHERE email = ? AND utilisateur_id IS NOT NULL", Long.class, email);
    }

    private static String periode(int n) {
        return C + "d000" + n;
    }

    private String eleve() {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, date_inscription_initiale, etablissement_id) "
                + "VALUES (?::uuid, ?, 'Cissé', 'Ali', '2013-01-01', 'M', 'ACTIF', 'EN_ATTENTE', '2026-10-01', ?::uuid)", id, "C-" + id.substring(0, 8), ECOLE);
        return id;
    }

    private void inscrit(String eleve) {
        jdbc.update("INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, 'NOUVELLE', '2026-10-01', 'VALIDE', ?::uuid)", eleve, CLASSE, ANNEE, ECOLE);
    }

    private String bulletin(String eleve, int trimestre, String moyenne) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO bulletin (id, eleve_id, classe_id, periode_id, moyenne_generale, statut, version, date_generation, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::numeric, 'BROUILLON', 1, now(), ?::uuid)", id, eleve, CLASSE, periode(trimestre), moyenne, ECOLE);
        return id;
    }

    private void note(String eleve, String type, int valeur) {
        String evaluation = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO evaluation (id, matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, date, bareme, coefficient, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, '2026-10-10', 20, 1, ?::uuid)", evaluation, MATIERE, CLASSE, C + "e0001", periode(1), type, ECOLE);
        jdbc.update("INSERT INTO note (id, evaluation_id, eleve_id, valeur, saisi_par_utilisateur_id, date_saisie, etablissement_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?, ?::uuid, now(), ?::uuid)", evaluation, eleve, valeur, C + "f0004", ECOLE);
    }

    private String moyenne(String eleve) throws Exception {
        return texte(200, HttpMethod.GET, "/api/notes/moyenne-matiere?eleveId=" + eleve + "&matiereId=" + MATIERE + "&periodeId=" + periode(1), DIRECTION, null);
    }

    private String inscrire(int attendu, String eleve) throws Exception {
        JsonNode r = corps(attendu, HttpMethod.POST, "/api/inscriptions", SECRETAIRE, Map.of("eleveId", eleve, "classeId", CLASSE, "anneeScolaireId", ANNEE, "type", "NOUVELLE"));
        return attendu == 201 ? r.get("id").asText() : null;
    }

    private JsonNode proposer(int redoublements, String... moyennes) throws Exception {
        String eleve = eleve();
        jdbc.update("UPDATE eleve SET nombre_redoublements = ? WHERE id = ?::uuid", redoublements, eleve);
        inscrit(eleve);
        for (int i = 0; i < 3; i++) {
            if (moyennes[i] != null) {
                bulletin(eleve, i + 1, moyennes[i]);
            }
        }
        return corps(201, HttpMethod.POST, "/api/decisions-fin-annee/proposer?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, DIRECTION, null);
    }

    private int paye(String eleve) throws Exception {
        return corps(200, HttpMethod.GET, "/api/paiements-scolarite/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, DIRECTION, null).get("montantPayeTotal").asInt();
    }

    // --- Appels ---

    private JsonNode corps(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return json.readTree(texte(attendu, methode, adresse, login, contenu));
    }

    private String texte(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return appel(attendu, methode, adresse, login, contenu).getContentAsString(StandardCharsets.UTF_8);
    }

    private MockHttpServletResponse appel(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        var requete = request(methode, adresse);
        if (login != null) {
            requete.header("Authorization", "Bearer " + jeton(login));
        }
        if (contenu != null) {
            requete.contentType("application/json").content(json.writeValueAsString(contenu));
        }
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        assertThat(reponse.getStatus()).as(methode + " " + adresse + " : " + reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
        return reponse;
    }

    private String jeton(String login) throws Exception {
        String connu = jetons.get(login);
        if (connu == null) {
            connu = json.readTree(mvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType("application/json")
                    .content(json.writeValueAsString(new LoginRequestDto(login, "Password123!")))).andReturn().getResponse().getContentAsString()).get("token").asText();
            jetons.put(login, connu);
        }
        return connu;
    }
}
