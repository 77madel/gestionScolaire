package com.gestionscolaire.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Une école neuve à chaque essai : une année en cours, un niveau, une direction. Les essais ne se gênent donc pas. */
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
public abstract class EcoleNeuveTest extends BaseIntegrationTest {

    /** Hachage de « Password123! ». */
    private static final String MOT_DE_PASSE = "$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;

    protected String ecole, annee, niveau, direction;
    protected LocalDate debutAnnee;

    @BeforeEach
    void creerLEcole() {
        ecole = id();
        jdbc.update("INSERT INTO etablissement (id, nom, adresse, profil) VALUES (?::uuid, 'École Neuve', 'Ségou, Mali', 'FONDAMENTAL')", ecole);
        debutAnnee = LocalDate.now().minusDays(60);
        annee = annee("2026-2027", debutAnnee, LocalDate.now().plusDays(200), "ACTIVE");
        jdbc.update("UPDATE etablissement SET annee_scolaire_active_id = ?::uuid WHERE id = ?::uuid", annee, ecole);
        niveau = niveau("7e année", 7);
        direction = compte("ADMINISTRATEUR", "Awa", "Sidibé");
    }

    protected static String id() {
        return UUID.randomUUID().toString();
    }

    protected String annee(String libelle, LocalDate debut, LocalDate fin, String statut) {
        String id = id();
        jdbc.update("INSERT INTO annee_scolaire (id, libelle, date_debut, date_fin, statut, etablissement_id) VALUES (?::uuid, ?, ?, ?, ?, ?::uuid)", id, libelle, debut, fin, statut, ecole);
        return id;
    }

    protected String niveau(String libelle, int ordre) {
        String id = id();
        jdbc.update("INSERT INTO niveau (id, libelle, ordre, cycle, etablissement_id) VALUES (?::uuid, ?, ?, 'FONDAMENTAL_2', ?::uuid)", id, libelle, ordre, ecole);
        return id;
    }

    protected String classe(String nom, int effectifMax) {
        String id = id();
        jdbc.update("INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?, ?, ?::uuid)", id, niveau, annee, nom, effectifMax, ecole);
        return id;
    }

    protected String salle(String nom, int capacite, String type) {
        String id = id();
        jdbc.update("INSERT INTO salle (id, nom, capacite, type_equipement, etablissement_id) VALUES (?::uuid, ?, ?, ?, ?::uuid)", id, nom + " " + id.substring(0, 6), capacite, type, ecole);
        return id;
    }

    /** Matière du niveau, avec ses heures par semaine. */
    protected String matiere(String libelle, int heures) {
        String id = id();
        jdbc.update("INSERT INTO matiere (id, libelle, code, etablissement_id) VALUES (?::uuid, ?, ?, ?::uuid)", id, libelle, id.substring(0, 8), ecole);
        jdbc.update("INSERT INTO matiere_niveau (id, matiere_id, niveau_id, coefficient, volume_horaire_hebdo, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 2, ?, ?::uuid)", id, niveau, heures, ecole);
        return id;
    }

    /** Enseignant avec un compte ; son login est « e » suivi du début de son id. */
    protected String enseignant(String prenom, String nom) {
        String id = id(), login = compte("ENSEIGNANT", prenom, nom);
        jdbc.update("INSERT INTO enseignant (id, utilisateur_id, matricule_enseignant, nom, prenom, statut, etablissement_id) SELECT ?::uuid, id, ?, ?, ?, 'ACTIF', ?::uuid FROM utilisateur WHERE login = ?",
                id, "E-" + id.substring(0, 8), nom, prenom, ecole, login);
        return id;
    }

    protected String loginDe(String enseignant) {
        return jdbc.queryForObject("SELECT u.login FROM enseignant e JOIN utilisateur u ON u.id = e.utilisateur_id WHERE e.id = ?::uuid", String.class, enseignant);
    }

    protected String affecter(String enseignant, String classe, String matiere, int heures) {
        String id = id();
        jdbc.update("INSERT INTO affectation_enseignant (id, enseignant_id, classe_id, matiere_id, annee_scolaire_id, volume_horaire, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, ?::uuid)",
                id, enseignant, classe, matiere, annee, heures, ecole);
        return id;
    }

    protected String eleve(String classe, String nom, String prenom, String sexe) {
        String id = id();
        jdbc.update("INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, lieu_naissance, sexe, statut_scolarite, statut_dossier, date_inscription_initiale, etablissement_id) "
                + "VALUES (?::uuid, ?, ?, ?, '2013-01-05', 'Ségou', ?, 'ACTIF', 'VALIDE', '2026-10-01', ?::uuid)", id, "N-" + id.substring(0, 8), nom, prenom, sexe, ecole);
        jdbc.update("INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, 'NOUVELLE', '2026-10-01', 'VALIDE', ?::uuid)", id, classe, annee, ecole);
        return id;
    }

    protected String compte(String role, String prenom, String nom) {
        String login = "n" + id().substring(0, 12);
        jdbc.update("INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id) VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, TRUE, now(), ?::uuid)",
                nom, prenom, login, MOT_DE_PASSE, role, ecole);
        return login;
    }

    protected String parent(String... eleves) {
        String login = compte("PARENT", "Fanta", "Traoré");
        jdbc.update("INSERT INTO tuteur (nom, prenom, telephone, utilisateur_id, etablissement_id) SELECT 'Traoré', 'Fanta', '70000000', id, etablissement_id FROM utilisateur WHERE login = ?", login);
        for (String eleve : eleves) {
            jdbc.update("INSERT INTO eleve_tuteur (eleve_id, tuteur_id, lien_parente, tuteur_principal, etablissement_id) SELECT ?::uuid, t.id, 'Mère', NOT EXISTS (SELECT 1 FROM eleve_tuteur p WHERE p.eleve_id = ?::uuid AND p.tuteur_principal), t.etablissement_id FROM tuteur t "
                    + "JOIN utilisateur u ON u.id = t.utilisateur_id WHERE u.login = ?", eleve, eleve, login);
        }
        return login;
    }

    /** Messages reçus dans l'application, du plus ancien au plus récent. */
    protected List<String> messages(String login) {
        return jdbc.queryForList("SELECT n.titre || ' : ' || n.message FROM notification_interne n JOIN utilisateur u ON u.id = n.destinataire_utilisateur_id WHERE u.login = ? ORDER BY n.date_creation", String.class, login);
    }

    protected String pdf(HttpMethod methode, String adresse, String login) throws Exception {
        try (PDDocument document = PDDocument.load(appel(200, methode, adresse, login, null).getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }

    protected JsonNode corps(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return json.readTree(texte(attendu, methode, adresse, login, contenu));
    }

    protected String texte(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
        return appel(attendu, methode, adresse, login, contenu).getContentAsString(StandardCharsets.UTF_8);
    }

    protected MockHttpServletResponse appel(int attendu, HttpMethod methode, String adresse, String login, Object contenu) throws Exception {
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

    private final java.util.Map<String, String> jetons = new java.util.HashMap<>();

    protected String jeton(String login) throws Exception {
        String connu = jetons.get(login);
        if (connu == null) {
            connu = json.readTree(mvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType("application/json")
                    .content(json.writeValueAsString(new LoginRequestDto(login, "Password123!")))).andReturn().getResponse().getContentAsString()).get("token").asText();
            jetons.put(login, connu);
        }
        return connu;
    }
}
