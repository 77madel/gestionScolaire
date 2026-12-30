package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DossierInscriptionService;
import com.gestionscolaire.service.PreinscriptionService;
import com.gestionscolaire.service.RelancePiecesService;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Élèves et familles (INS-01 à INS-16), de bout en bout. */
@Sql(scripts = {"/donnees/etablissement-b.sql", "/donnees/ecole-c.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class ElevesFamillesTest extends BaseIntegrationTest {

    private static final String C = "ec0c0000-0000-0000-0000-0000000";
    private static final String ECOLE = C + "0e7ab", ANNEE = C + "a0001", CLASSE = C + "c0001", NIVEAU = C + "b0007";
    private static final String DIRECTION = "direction.c", ADJOINT = "adjoint.c", SECRETAIRE = "secretaire.c", MAITRE = "maitre.c";
    private static final byte[] PDF = "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RelancePiecesService relances;
    @Autowired private DossierInscriptionService dossiers;
    @Autowired private PreinscriptionService preinscriptions;
    @MockitoBean private EmailGateway emailGateway;
    @Autowired private com.gestionscolaire.messages.EnvoiMessagesFamilles envoi;
    private final Map<String, String> jetons = new ConcurrentHashMap<>();
    /** Lettres propres à chaque essai : les noms ne se ressemblent pas d'un essai à l'autre. */
    private String marque;

    @BeforeEach
    void preparer() {
        marque = UUID.randomUUID().toString().replaceAll("[^a-f0-9]", "").chars().limit(12).mapToObj(c -> String.valueOf((char) ('a' + Character.digit(c, 16)))).reduce("", String::concat);
        jdbc.update("DELETE FROM reglage_inscription WHERE etablissement_id = ?::uuid", ECOLE);
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        when(emailGateway.estConfiguree()).thenReturn(true);
    }

    // --- Dossier et parents ---

    @Test
    void leDossierCompletSEnregistreEtNePerdRien() throws Exception {
        Map<String, Object> fiche = fiche("Coulibaly", "Awa", "2013-05-07");
        fiche.putAll(Map.of("nina", "12345678901234X", "matriculeOfficiel", "MEN-77", "naissanceApproximative", true, "nationalite", "Malienne", "nomPere", "Modibo", "nomMere", "Fanta",
                "commune", "Kayes", "accordDonnees", true, "accordPhoto", false, "accordPar", "Fanta Traoré"));
        fiche.put("statutDossier", "VALIDE");
        JsonNode cree = corps(201, HttpMethod.POST, "/api/eleves", SECRETAIRE, fiche);
        assertThat(cree.get("statutDossier").asText()).isEqualTo("EN_ATTENTE");
        assertThat(cree.get("nina").asText()).isEqualTo("12345678901234X");
        assertThat(cree.get("accordDate").asText()).isEqualTo(LocalDate.now().toString());
        String id = cree.get("id").asText();
        jdbc.update("UPDATE eleve SET photo = 'eleves/x.jpg', nombre_redoublements = 1 WHERE id = ?::uuid", id);
        fiche.put("commune", "Bamako");
        fiche.put("photo", "ailleurs/secret.pdf");
        JsonNode modifie = corps(200, HttpMethod.PUT, "/api/eleves/" + id, SECRETAIRE, fiche);
        assertThat(modifie.get("commune").asText()).isEqualTo("Bamako");
        assertThat(jdbc.queryForMap("SELECT photo, nombre_redoublements, matricule FROM eleve WHERE id = ?::uuid", id))
                .containsEntry("photo", "eleves/x.jpg").containsEntry("nombre_redoublements", 1).containsEntry("matricule", cree.get("matricule").asText());
    }

    @Test
    void laSanteResteChiffreeEtReserveeALaDirection() throws Exception {
        String id = eleve("Keita", "2013-05-07");
        appel(200, HttpMethod.PUT, "/api/eleves/" + id + "/sante", DIRECTION, Map.of("informationsUrgence", "Asthme", "contactUrgence", "70000000"));
        assertThat(corps(200, HttpMethod.GET, "/api/eleves/" + id + "/sante", DIRECTION, null).get("informationsUrgence").asText()).isEqualTo("Asthme");
        assertThat(jdbc.queryForObject("SELECT informations_urgence FROM sante_eleve WHERE eleve_id = ?::uuid", String.class, id)).doesNotContain("Asthme");
        appel(403, HttpMethod.GET, "/api/eleves/" + id + "/sante", SECRETAIRE, null);
        appel(403, HttpMethod.GET, "/api/eleves/" + id + "/sante", MAITRE, null);
    }

    @Test
    void unParentConnuGardeUneSeuleFiche() throws Exception {
        String premier = eleve("Traore", "2012-01-01"), second = eleve("Traore", "2015-02-02"), telephone = telephone();
        JsonNode lien = parent(premier, telephone, null);
        JsonNode autre = parent(second, "+223 " + telephone, null);
        assertThat(autre.get("personneId").asText()).isEqualTo(lien.get("personneId").asText());
        assertThat(autre.get("autresEnfants")).hasSize(1);
        appel(409, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, responsable(premier, telephone, null));
        assertThat(corps(200, HttpMethod.GET, "/api/tuteurs/connus?q=" + telephone, SECRETAIRE, null)).hasSize(1);
        appel(403, HttpMethod.GET, "/api/tuteurs/connus?q=" + telephone, MAITRE, null);
        // Retirer le lien d'un enfant garde la fiche de l'autre.
        appel(204, HttpMethod.DELETE, "/api/tuteurs/" + lien.get("id").asText(), SECRETAIRE, null);
        assertThat(corps(200, HttpMethod.GET, "/api/tuteurs/eleve/" + second, SECRETAIRE, null)).hasSize(1);
    }

    @Test
    void unDoublonSeRepereMalgreLOrthographe() throws Exception {
        String nom = "Cou" + marque;
        String connu = corps(201, HttpMethod.POST, "/api/eleves", SECRETAIRE, fiche(nom, "Aïssata", "2013-05-07")).get("id").asText();
        JsonNode trouves = corps(200, HttpMethod.POST, "/api/eleves/doublons", SECRETAIRE, Map.of("nom", nom.replace("Cou", "Kou"), "prenom", "Aissata", "dateNaissance", "2013-07-05"));
        assertThat(trouves).hasSize(1);
        assertThat(trouves.get(0).get("id").asText()).isEqualTo(connu);
        assertThat(corps(200, HttpMethod.POST, "/api/eleves/doublons", SECRETAIRE, Map.of("nom", nom, "prenom", "Aïssata", "dateNaissance", "2009-01-01"))).isEmpty();
    }

    // --- Validation ---

    @Test
    void laDirectionDecideEtLeSecretariatEstPrevenu() throws Exception {
        String eleve = eleve("Diallo", "2013-05-07"), email = marque + "@exemple.ml";
        parent(eleve, telephone(), email);
        String id = inscrire(eleve);
        assertThat(messages(DIRECTION, "Inscriptions à valider")).isEqualTo(1);
        inscrire(eleve("Diallo", "2010-05-07"));
        assertThat(messages(DIRECTION, "Inscriptions à valider")).isEqualTo(1);
        for (String decision : List.of("valider", "provisoire", "correction?motif=x", "rejeter?motif=x")) {
            appel(403, HttpMethod.POST, "/api/inscriptions/" + id + "/" + decision, SECRETAIRE, null);
        }
        JsonNode dossier = corps(200, HttpMethod.GET, "/api/inscriptions/" + id + "/dossier", DIRECTION, null);
        assertThat(dossier.get("piecesManquantes").toString()).isEqualTo("[\"EXTRAIT_NAISSANCE\"]");
        assertThat(dossier.get("saisiPar").asText()).isEqualTo("Rokia Konaté");
        assertThat(dossier.get("fraisInscriptionPayes").asBoolean()).isFalse();

        appel(409, HttpMethod.POST, "/api/inscriptions/" + id + "/correction?motif=", DIRECTION, null);
        appel(200, HttpMethod.POST, "/api/inscriptions/" + id + "/correction?motif=Photo floue", DIRECTION, null);
        assertThat(messages(SECRETAIRE, "Inscription à corriger")).isPositive();
        assertThat(corps(200, HttpMethod.POST, "/api/inscriptions/" + id + "/soumettre", SECRETAIRE, null).get("statut").asText()).isEqualTo("EN_ATTENTE");

        assertThat(comptes(email)).isZero();
        corps(200, HttpMethod.POST, "/api/inscriptions/" + id + "/provisoire", DIRECTION, null);
        assertThat(comptes(email)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT date_validite FROM carte_eleve WHERE eleve_id = ?::uuid AND statut = 'ACTIVE'", LocalDate.class, eleve)).isEqualTo(LocalDate.now().plusDays(90));
        assertThat(corps(200, HttpMethod.GET, "/api/inscriptions/classe/" + CLASSE + "?size=200", DIRECTION, null).toString()).contains(id);
        corps(200, HttpMethod.POST, "/api/inscriptions/" + id + "/valider", DIRECTION, null);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM carte_eleve WHERE eleve_id = ?::uuid AND statut = 'ACTIVE'", Long.class, eleve)).isEqualTo(1);
        appel(409, HttpMethod.POST, "/api/inscriptions/" + id + "/rejeter?motif=Trop tard", DIRECTION, null);
    }

    @Test
    void unAccueilProvisoireRefuseRendLaCarteInutile() throws Exception {
        String eleve = eleve("Sow", "2013-05-07"), id = inscrire(eleve);
        appel(409, HttpMethod.POST, "/api/inscriptions/" + id + "/provisoire?jusquAu=2020-01-01", DIRECTION, null);
        corps(200, HttpMethod.POST, "/api/inscriptions/" + id + "/provisoire?motif=Extrait à venir", DIRECTION, null);
        corps(200, HttpMethod.POST, "/api/inscriptions/" + id + "/rejeter?motif=Extrait jamais fourni", DIRECTION, null);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM carte_eleve WHERE eleve_id = ?::uuid AND statut = 'ACTIVE'", Long.class, eleve)).isZero();
        assertThat(jdbc.queryForObject("SELECT statut_scolarite FROM eleve WHERE id = ?::uuid", String.class, eleve)).isEqualTo("EN_ATTENTE_DECISION");
    }

    @Test
    void leLotLaisseDeCoteLesDossiersARegarder() throws Exception {
        String sansPiece = inscrire(eleve("Ba", "2013-05-07")), complet = inscrire(eleve("Dem", "2011-03-04"));
        joindre(complet, "JUGEMENT_SUPPLETIF");
        JsonNode r = corps(200, HttpMethod.POST, "/api/inscriptions/valider-lot", DIRECTION, Map.of("ids", List.of(sansPiece, complet)));
        assertThat(r.get("valides").asInt()).isEqualTo(1);
        assertThat(r.get("ecartes")).hasSize(1);
        assertThat(r.get("ecartes").get(0).get("raison").asText()).contains("extrait de naissance");
        assertThat(jdbc.queryForObject("SELECT statut FROM inscription WHERE id = ?::uuid", String.class, sansPiece)).isEqualTo("EN_ATTENTE");
        appel(403, HttpMethod.POST, "/api/inscriptions/valider-lot", SECRETAIRE, Map.of("ids", List.of(sansPiece)));
    }

    @Test
    void unePieceRefuseeManqueDeNouveau() throws Exception {
        String id = inscrire(eleve("Sy", "2013-05-07")), piece = joindre(id, "EXTRAIT_NAISSANCE");
        assertThat(manquantes(id)).isEmpty();
        appel(409, HttpMethod.POST, "/api/pieces-justificatives/" + piece + "/controle?statut=REFUSEE", SECRETAIRE, null);
        appel(200, HttpMethod.POST, "/api/pieces-justificatives/" + piece + "/controle?statut=REFUSEE&motif=Illisible", SECRETAIRE, null);
        assertThat(manquantes(id)).hasSize(1);
    }

    @Test
    void laDirectionEstRappeleeUneFoisParDossier() throws Exception {
        String id = inscrire(eleve("Kone", "2013-05-07"));
        jdbc.update("UPDATE inscription SET soumis_le = now() - interval '3 days' WHERE id = ?::uuid", id);
        assertThat(corps(200, HttpMethod.GET, "/api/inscriptions/" + id + "/dossier", DIRECTION, null).get("enRetard").asBoolean()).isTrue();
        auNomDeLEcole(dossiers::rappeler);
        assertThat(messages(ADJOINT, "Inscriptions en retard")).isEqualTo(1);
        jdbc.update("DELETE FROM notification_interne WHERE titre = 'Inscriptions en retard'");
        auNomDeLEcole(dossiers::rappeler);
        assertThat(messages(ADJOINT, "Inscriptions en retard")).isZero();
    }

    // --- Rappels des pièces ---

    @Test
    void uneFamilleRecoitUnSeulMessagePourTousSesEnfants() throws Exception {
        String premier = eleve("Dia", "2012-01-01"), second = eleve("Dia", "2015-02-02"), telephone = telephone(), email = marque + "@exemple.ml";
        parent(premier, telephone, email);
        parent(second, telephone, email);
        String a = inscrire(premier), b = inscrire(second);
        jdbc.update("UPDATE inscription SET date_inscription = CURRENT_DATE - 8 WHERE id IN (?::uuid, ?::uuid)", a, b);
        auNomDeLEcole(relances::relancerAutomatiquement);
        verify(emailGateway, never()).envoyer(eq(email), any(), any());

        reglages(Map.of("relancesActives", true));
        auNomDeLEcole(relances::relancerAutomatiquement);
        auNomDeLEcole(relances::relancerAutomatiquement);
        envoi.envoyer();
        verify(emailGateway, times(1)).envoyer(eq(email), any(), contains("extrait de naissance"));
        assertThat(jdbc.queryForObject("SELECT nombre_relances FROM inscription WHERE id = ?::uuid", Integer.class, b)).isEqualTo(1);
        appel(409, HttpMethod.POST, "/api/inscriptions/" + a + "/rappel-pieces", SECRETAIRE, null);

        jdbc.update("UPDATE inscription SET derniere_relance_le = CURRENT_DATE - 7, nombre_relances = 3 WHERE id IN (?::uuid, ?::uuid)", a, b);
        clearInvocations(emailGateway);
        auNomDeLEcole(relances::relancerAutomatiquement);
        envoi.envoyer();
        verify(emailGateway, never()).envoyer(eq(email), any(), any());
    }

    @Test
    void lesReglagesSontAuxMainsDeLaDirection() throws Exception {
        appel(403, HttpMethod.PUT, "/api/inscriptions/reglages", SECRETAIRE, reglage(Map.of()));
        appel(400, HttpMethod.PUT, "/api/inscriptions/reglages", DIRECTION, reglage(Map.of("relancesMax", 0)));
        String id = inscrire(eleve("Toure", "2013-05-07"));
        reglages(Map.of("pieces", List.of(Map.of("type", "CERTIFICAT_SCOLARITE", "cas", "NOUVEAUX"))));
        assertThat(manquantes(id)).containsExactly("CERTIFICAT_SCOLARITE");
        reglages(Map.of("pieces", List.of()));
        assertThat(manquantes(id)).isEmpty();
    }

    // --- Préinscription ---

    @Test
    void unePreinscriptionNEntreQuApresLeSecretariat() throws Exception {
        String page = "/api/public/preinscriptions/" + ECOLE;
        assertThat(corps(200, HttpMethod.GET, page, null, null).get("ouverte").asBoolean()).isFalse();
        appel(409, HttpMethod.POST, page, null, demande());
        reglages(Map.of("preinscriptionOuverte", true));
        assertThat(corps(200, HttpMethod.GET, page, null, null).get("niveaux")).hasSize(2);
        Map<String, Object> sansAccord = demande();
        sansAccord.put("accordDonnees", false);
        appel(400, HttpMethod.POST, page, null, sansAccord);

        JsonNode acces = corps(201, HttpMethod.POST, page, null, demande());
        String numero = acces.get("numero").asText(), code = acces.get("code").asText();
        assertThat(suivi(numero, "AAAA-AAAA")).isEqualTo(404);
        assertThat(suivi(numero, code)).isEqualTo(200);
        var piece = multipart(page + "/pieces").file(new MockMultipartFile("fichier", "extrait.pdf", "application/pdf", PDF)).param("type", "EXTRAIT_NAISSANCE")
                .header("X-Preinscription-Numero", numero).header("X-Preinscription-Code", code);
        assertThat(mvc.perform(piece).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM eleve WHERE prenom = ?", Long.class, "Oumar " + marque)).isZero();

        appel(403, HttpMethod.GET, "/api/preinscriptions", MAITRE, null);
        JsonNode recue = corps(200, HttpMethod.GET, "/api/preinscriptions", SECRETAIRE, null).get("content");
        String id = jdbc.queryForObject("SELECT id::text FROM preinscription WHERE numero = ? AND etablissement_id = ?::uuid", String.class, numero, ECOLE);
        assertThat(recue.toString()).contains(id);
        appel(404, HttpMethod.POST, "/api/preinscriptions/" + id + "/accepter", SECRETAIRE, Map.of("classeId", UUID.randomUUID()));
        String inscription = corps(200, HttpMethod.POST, "/api/preinscriptions/" + id + "/accepter", SECRETAIRE, Map.of("classeId", CLASSE)).get("inscriptionId").asText();
        JsonNode dossier = corps(200, HttpMethod.GET, "/api/inscriptions/" + inscription + "/dossier", DIRECTION, null);
        assertThat(dossier.get("canal").asText()).isEqualTo("EN_LIGNE");
        assertThat(dossier.get("piecesManquantes")).isEmpty();
        assertThat(dossier.get("responsableConnu").asBoolean()).isTrue();
        appel(409, HttpMethod.POST, "/api/preinscriptions/" + id + "/refuser", SECRETAIRE, Map.of("motif", "Trop tard"));
    }

    @Test
    void unInconnuNeChangePasLesCoordonneesDUnParent() throws Exception {
        String eleve = eleve("Sissoko", "2012-01-01"), telephone = telephone();
        parent(eleve, telephone, marque + "@exemple.ml");
        reglages(Map.of("preinscriptionOuverte", true));
        Map<String, Object> demande = demande();
        demande.putAll(Map.of("tuteurNom", "Traoré", "tuteurPrenom", "Fanta", "tuteurTelephone", telephone, "tuteurEmail", "voleur@exemple.ml"));
        String numero = corps(201, HttpMethod.POST, "/api/public/preinscriptions/" + ECOLE, null, demande).get("numero").asText();
        String id = jdbc.queryForObject("SELECT id::text FROM preinscription WHERE numero = ? AND etablissement_id = ?::uuid", String.class, numero, ECOLE);
        corps(200, HttpMethod.POST, "/api/preinscriptions/" + id + "/accepter", SECRETAIRE, Map.of("classeId", CLASSE));
        assertThat(jdbc.queryForList("SELECT email FROM tuteur WHERE telephone = ?", String.class, telephone)).containsExactly(marque + "@exemple.ml");
    }

    @Test
    void uneDemandeAncienneSEfface() throws Exception {
        reglages(Map.of("preinscriptionOuverte", true));
        String numero = corps(201, HttpMethod.POST, "/api/public/preinscriptions/" + ECOLE, null, demande()).get("numero").asText();
        auNomDeLEcole(() -> preinscriptions.effacerAnciennes(6));
        String compte = "SELECT COUNT(*) FROM preinscription WHERE numero = ? AND etablissement_id = ?::uuid";
        assertThat(jdbc.queryForObject(compte, Long.class, numero, ECOLE)).isEqualTo(1);
        jdbc.update("UPDATE preinscription SET deposee_le = now() - interval '7 months' WHERE numero = ? AND etablissement_id = ?::uuid", numero, ECOLE);
        auNomDeLEcole(() -> preinscriptions.effacerAnciennes(6));
        assertThat(jdbc.queryForObject(compte, Long.class, numero, ECOLE)).isZero();
    }

    // --- Données ---

    private Map<String, Object> fiche(String nom, String prenom, String naissance) {
        return new HashMap<>(Map.of("nom", nom, "prenom", prenom, "dateNaissance", naissance, "sexe", "F", "statutScolarite", "ACTIF"));
    }

    private String eleve(String nom, String naissance) throws Exception {
        return corps(201, HttpMethod.POST, "/api/eleves", SECRETAIRE, fiche(nom, marque.substring(naissance.charAt(3) - '0'), naissance)).get("id").asText();
    }

    private Map<String, Object> responsable(String eleve, String telephone, String email) {
        Map<String, Object> t = new HashMap<>(Map.of("eleveId", eleve, "nom", "Traoré", "prenom", "Fanta", "lienParente", "Mère", "telephone", telephone, "tuteurPrincipal", true));
        t.put("email", email);
        return t;
    }

    private JsonNode parent(String eleve, String telephone, String email) throws Exception {
        return corps(201, HttpMethod.POST, "/api/tuteurs", SECRETAIRE, responsable(eleve, telephone, email));
    }

    private String telephone() {
        return "6" + (1_000_000 + Math.floorMod(marque.hashCode(), 8_999_999));
    }

    private String inscrire(String eleve) throws Exception {
        return corps(201, HttpMethod.POST, "/api/inscriptions", SECRETAIRE, Map.of("eleveId", eleve, "classeId", CLASSE, "anneeScolaireId", ANNEE, "type", "NOUVELLE")).get("id").asText();
    }

    private String joindre(String inscription, String type) throws Exception {
        MockHttpServletResponse r = mvc.perform(multipart("/api/pieces-justificatives/inscription/" + inscription).file(new MockMultipartFile("fichier", "piece.pdf", "application/pdf", PDF))
                .param("type", type).header("Authorization", "Bearer " + jeton(SECRETAIRE))).andReturn().getResponse();
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(201);
        return json.readTree(r.getContentAsString()).get("id").asText();
    }

    private List<String> manquantes(String inscription) throws Exception {
        JsonNode m = corps(200, HttpMethod.GET, "/api/inscriptions/" + inscription + "/dossier", SECRETAIRE, null).get("piecesManquantes");
        return json.convertValue(m, json.getTypeFactory().constructCollectionType(List.class, String.class));
    }

    private Map<String, Object> reglage(Map<String, Object> changements) {
        Map<String, Object> r = new HashMap<>(Map.of("pieces", List.of(Map.of("type", "EXTRAIT_NAISSANCE", "cas", "TOUS")), "relancesActives", false, "premiereRelanceJours", 7,
                "intervalleJours", 7, "relancesMax", 3, "rappelValidationHeures", 48, "dureeProvisoireJours", 90, "preinscriptionOuverte", false));
        r.putAll(changements);
        return r;
    }

    private void reglages(Map<String, Object> changements) throws Exception {
        appel(200, HttpMethod.PUT, "/api/inscriptions/reglages", DIRECTION, reglage(changements));
    }

    private Map<String, Object> demande() {
        return new HashMap<>(Map.of("nom", "Sangaré", "prenom", "Oumar " + marque, "dateNaissance", "2013-01-01", "sexe", "M", "niveauId", NIVEAU, "tuteurNom", "Sangaré",
                "tuteurPrenom", "Bakary " + marque, "tuteurLien", "Père", "tuteurTelephone", telephone(), "tuteurLangue", "Bambara")) {{
            put("accordDonnees", true);
            put("accordPhoto", true);
        }};
    }

    private int suivi(String numero, String code) throws Exception {
        return mvc.perform(request(HttpMethod.GET, "/api/public/preinscriptions/" + ECOLE + "/suivi").header("X-Preinscription-Numero", numero)
                .header("X-Preinscription-Code", code)).andReturn().getResponse().getStatus();
    }

    private long comptes(String email) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM tuteur WHERE email = ? AND utilisateur_id IS NOT NULL", Long.class, email);
    }

    private long messages(String login, String titre) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification_interne n JOIN utilisateur u ON u.id = n.destinataire_utilisateur_id WHERE u.login = ? AND n.titre = ? AND NOT n.lue",
                Long.class, login, titre);
    }

    private void auNomDeLEcole(Runnable tache) {
        TenantContext.set(UUID.fromString(ECOLE));
        try {
            tache.run();
        } finally {
            TenantContext.clear();
        }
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
