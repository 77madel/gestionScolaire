package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Jury, délibération, procès-verbal, publication et relevés (EF-JUR-01 à 10, EF-DIP-01, 03 et 04). */
class JuryApiTest extends PlanningTestBase {

    private static final String JURYS = API + "/jurys";
    private static final String EVALUATIONS = API + "/evaluations";

    @Autowired
    private ApplicationContext applicationContext;
    private String enseignant;
    private UUID inscriptionBah;
    private UUID compteResponsable;

    /** Keita préside, le responsable siège. */
    @BeforeEach
    void preparerJury() throws Exception {
        enseignant = jetonDe("keita.planning");
        inscriptionBah = etudiant("P-0002", "Bah", "Issa", null);
        compteResponsable = jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = 'resp.univc'", UUID.class);
    }

    @Test
    void leJurySOuvreQuandToutesLesNotesSontVerrouillees() throws Exception {
        assertThat(lire(scolarite, get(JURYS + semestre())).at("/jurys/0/statut").asText()).isEqualTo("PREPARE");
        appeler(scolarite, put(JURYS), jury(1, compteKeita, compteResponsable)).andExpect(status().isForbidden());
        assertThat(message(appeler(responsable, put(JURYS), jury(1, compteKeita, compteKeita)))).contains("qu'une fois");
        appeler(responsable, put(JURYS), jury(1, compteKeita, compteAwa)).andExpect(status().isNotFound());
        String id = constituer(1);
        assertThat(message(ouvrir(id))).contains("Algorithmique");
        noter("12", "9.5");
        appeler(responsable, post(JURYS + "/" + id + "/ouvrir"), null).andExpect(status().isConflict());
        JsonNode ouvert = lireCorps(ouvrir(id).andExpect(status().isOk()));
        assertThat(ouvert.at("/etudiants/0/proposee").asText()).isEqualTo("RATTRAPAGE");
        assertThat(ouvert.at("/etudiants/1/proposee").asText()).isEqualTo("VALIDE");

        // Seuls les membres voient la délibération.
        assertThat(message(appeler(scolarite, get(JURYS + "/" + id), null))).contains("membres du jury");
        appeler(jetonDe("awa.planning"), get(JURYS + "/" + id), null).andExpect(status().isForbidden());
        assertThat(lire(enseignant, get(JURYS + "/miens"))).hasSize(1);
        appeler(enseignant, get(JURYS + semestre()), null).andExpect(status().isForbidden());

        // Pendant la délibération, ni les notes ni les règles ne changent.
        assertThat(message(controle(direction, "renvoyer", 1))).contains("suspendre");
        assertThat(message(appeler(direction, post(API + "/maquettes/" + maquette + "/regles"), Map.of("motif", "Conseil", "regles", reglesDeCalcul(9, 40, 60)))))
                .contains("jury délibère");
        assertThat(message(appeler(responsable, put(JURYS), jury(1, compteKeita, compteResponsable)))).contains("ne change plus");
        appeler(enseignant, post(JURYS + "/" + id + "/suspendre"), null).andExpect(status().isOk());
        controle(direction, "renvoyer", 1).andExpect(status().isOk());
    }

    @Test
    void lesPointsEtLesEcartsSontMotives() throws Exception {
        String id = ouvert("12", "9.5");
        assertThat(message(decider(id, inscriptionBah, "VALIDE", "Bon élève"))).contains("points de jury");
        assertThat(message(decider(id, inscriptionBah, "DETTE", "Bon élève"))).contains("15 crédits");
        assertThat(message(decider(id, inscriptionBah, "AJOURNE", null))).contains("pourquoi");
        decider(id, inscriptionBah, "RATTRAPAGE", null).andExpect(status().isOk());
        assertThat(message(points(id, inscriptionBah, 0.5, null))).contains("motif");
        assertThat(message(points(id, inscriptionAwa, 0.5, "Assiduité"))).contains("déjà acquise");

        JsonNode bah = lireCorps(points(id, inscriptionBah, 0.5, "Progrès constants").andExpect(status().isOk()));
        assertThat(bah.at("/resultat/creditsAcquis").asInt()).isEqualTo(15);
        assertThat(bah.get("proposee").asText()).isEqualTo("VALIDE");
        assertThat(bah.get("decision").isNull()).isTrue();
        assertThat(message(signer(id))).contains("2 étudiants").contains("Issa Bah");
        appeler(responsable, post(JURYS + "/" + id + "/confirmer"), null).andExpect(status().isOk());
        appeler(responsable, post(JURYS + "/" + id + "/signer"), null).andExpect(status().isConflict());
        JsonNode signe = lireCorps(signer(id).andExpect(status().isOk()));
        assertThat(signe.at("/pvs/0/numero").asText()).startsWith("PV-").endsWith("-00001");
        String pdf = pdf(appeler(scolarite, get(API + "/proces-verbaux/" + signe.at("/pvs/0/id").asText() + "/pdf"), null));
        assertThat(pdf).contains("Oumar Keita").contains("+0,50 en UE1. Progrès constants").contains("Bah Issa").contains("Validé : 2");
        assertThat(message(points(id, inscriptionBah, 1, "Encore"))).contains("pas ouverte");
    }

    @Test
    void laSimulationNeChangeRien() throws Exception {
        String id = ouvert("12", "9.5");
        Map<String, Object> regles = reglesDeCalcul(9, 40, 60);
        JsonNode r = lireCorps(appeler(enseignant, post(JURYS + "/" + id + "/simuler"), regles).andExpect(status().isOk()));
        assertThat(r.get("effets")).hasSize(1);
        assertThat(r.at("/effets/0/avant").asText()).isEqualTo("RATTRAPAGE");
        assertThat(r.at("/effets/0/apres").asText()).isEqualTo("VALIDE");
        assertThat(lire(enseignant, get(JURYS + "/" + id)).at("/etudiants/0/proposee").asText()).isEqualTo("RATTRAPAGE");
        // Une dette autorisée devient possible.
        regles = reglesDeCalcul(10, 40, 60);
        regles.put("creditsDetteMax", 15);
        assertThat(lireCorps(appeler(enseignant, post(JURYS + "/" + id + "/simuler"), regles).andExpect(status().isOk())).get("effets")).isEmpty();
    }

    @Test
    void lesResultatsNeSortentQuApresPublication() throws Exception {
        String awa = jetonDe("awa.planning");
        String resultats = API + "/garant/etudiants/" + garant("pere.awa", inscriptionAwa, true, false, false) + "/resultats";
        garant("mere.awa", inscriptionAwa, false, true, true);
        String pere = jetonDe("pere.awa");
        String id = signe("12", "4");
        assertThat(lire(pere, get(resultats))).isEmpty();
        assertThat(lire(awa, get(API + "/mes-resultats"))).isEmpty();
        assertThat(message(releves(pv(id), false))).contains("pas encore publiés");
        assertThat(message(controle(direction, "renvoyer", 1))).contains("signé");
        appeler(scolarite, post(JURYS + "/" + id + "/publier"), Map.of()).andExpect(status().isForbidden());

        publier(id, LocalDateTime.now().plusDays(2)).andExpect(status().isOk());
        assertThat(lire(awa, get(API + "/mes-resultats"))).isEmpty();
        ReflectionTestUtils.invokeMethod(applicationContext.getBean("publicationResultats"), "annoncer");
        assertThat(notifications(compteAwa)).isZero();
        // La date arrive : l'étudiant est prévenu une seule fois.
        jdbc.update("UPDATE univ_pv SET publication_le = now() - interval '1 minute'");
        for (int i = 0; i < 2; i++) {
            ReflectionTestUtils.invokeMethod(applicationContext.getBean("publicationResultats"), "annoncer");
        }
        JsonNode miens = lire(awa, get(API + "/mes-resultats"));
        assertThat(miens).hasSize(1);
        assertThat(miens.at("/0/decision").asText()).isEqualTo("VALIDE");
        assertThat(miens.toString()).doesNotContain("motif").doesNotContain("Bah");
        assertThat(notifications(compteAwa)).isEqualTo(1);
        assertThat(lire(pere, get(resultats))).isEqualTo(miens);
        assertThat(jdbc.queryForList("SELECT u.login || ' ' || n.message FROM notification_interne n JOIN utilisateur u ON u.id = n.destinataire_utilisateur_id WHERE u.login LIKE '%.awa'", String.class))
                .singleElement().asString().startsWith("pere.awa Les résultats de Awa Diallo sont publiés");
        publier(id, null).andExpect(status().isConflict());
    }

    @Test
    void unPvRouvertResteLisibleEtAnnuleSesReleves() throws Exception {
        String id = signe("12", "4");
        publier(id, null).andExpect(status().isOk());
        String premier = pv(id);
        String texte = pdf(releves(premier, false));
        assertThat(texte).contains("Diallo Awa").contains("Bah Issa").contains("RELEVÉ DE NOTES");
        String numero = jdbc.queryForObject("SELECT numero FROM univ_releve WHERE inscription_id = ?", String.class, inscriptionAwa);
        String code = jdbc.queryForObject("SELECT code FROM univ_releve WHERE inscription_id = ?", String.class, inscriptionAwa);
        assertThat(texte).contains(numero).contains(code);
        assertThat(pdf(releves(premier, false, inscriptionAwa))).contains(numero).doesNotContain("Bah");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_releve", Integer.class)).isEqualTo(2);
        assertThat(message(releves(premier, true))).contains("semestre 2");
        JsonNode public1 = lireCorps(appeler(null, get("/api/public/releves/" + code.toLowerCase()), null).andExpect(status().isOk()));
        assertThat(public1.get("valide").asBoolean()).isTrue();
        assertThat(public1.get("nom").asText()).isEqualTo("Diallo");
        assertThat(public1.toString()).doesNotContain("moyenne").doesNotContain("decision");
        appeler(null, get("/api/public/releves/AAAA-AAAA-AAAA"), null).andExpect(status().isNotFound());

        appeler(responsable, post(JURYS + "/" + id + "/rouvrir"), Map.of("motif", "Erreur")).andExpect(status().isForbidden());
        appeler(direction, post(JURYS + "/" + id + "/rouvrir"), Map.of("motif", " ")).andExpect(status().isBadRequest());
        appeler(direction, post(JURYS + "/" + id + "/rouvrir"), Map.of("motif", "Recours de Bah")).andExpect(status().isOk());
        assertThat(lireCorps(appeler(null, get("/api/public/releves/" + code), null)).get("valide").asBoolean()).isFalse();
        assertThat(lire(jetonDe("awa.planning"), get(API + "/mes-resultats"))).isEmpty();
        assertThat(lire(scolarite, get(API + "/proces-verbaux/" + premier)).at("/pv/enVigueur").asBoolean()).isFalse();

        ouvrir(id).andExpect(status().isOk());
        JsonNode pvs = lireCorps(signer(id).andExpect(status().isOk())).get("pvs");
        assertThat(pvs).hasSize(2);
        assertThat(pvs.at("/0/version").asInt()).isEqualTo(2);
        assertThat(pvs.at("/0/motif").asText()).isEqualTo("Recours de Bah");
        assertThat(message(releves(premier, false))).contains("remplacé");
    }

    @Test
    void leRattrapageSuitLePremierJury() throws Exception {
        String premier = signe("12", "4");
        String second = constituer(2);
        assertThat(message(ouvrir(second))).contains("Algorithmique");
        epreuve("RATTRAPAGE", PASSE.plusDays(3));
        String rattrapage = idEpreuve("RATTRAPAGE");
        saisir(rattrapage, note(inscriptionBah, "8"));
        controle(responsable, "verrouiller", 2).andExpect(status().isOk());
        JsonNode r = lireCorps(ouvrir(second).andExpect(status().isOk()));
        assertThat(r.get("etudiants")).hasSize(1);
        assertThat(r.at("/etudiants/0/proposee").asText()).isEqualTo("AJOURNE");
        assertThat(message(appeler(direction, post(JURYS + "/" + premier + "/rouvrir"), Map.of("motif", "Erreur")))).contains("rattrapage");
        assertThat(message(decider(second, inscriptionBah, "RATTRAPAGE", "Encore"))).contains("pas possible");
        appeler(enseignant, post(JURYS + "/" + second + "/confirmer"), null).andExpect(status().isOk());
        signer(second).andExpect(status().isOk());
    }

    // --- Aides ---

    private String semestre() {
        return "?annee=" + annee + "&formation=" + formation + "&semestre=1";
    }

    private Map<String, Object> jury(int session, UUID president, UUID... membres) {
        return Map.of("anneeId", annee, "formationId", formation, "semestre", 1, "session", session, "presidentId", president, "membreIds", List.of(membres));
    }

    private String constituer(int session) throws Exception {
        return lireCorps(appeler(responsable, put(JURYS), jury(session, compteKeita, compteResponsable)).andExpect(status().isOk())).get("id").asText();
    }

    private String ouvert(String awa, String bah) throws Exception {
        noter(awa, bah);
        String id = constituer(1);
        ouvrir(id).andExpect(status().isOk());
        return id;
    }

    private String signe(String awa, String bah) throws Exception {
        String id = ouvert(awa, bah);
        appeler(enseignant, post(JURYS + "/" + id + "/confirmer"), null).andExpect(status().isOk());
        signer(id).andExpect(status().isOk());
        return id;
    }

    private ResultActions ouvrir(String id) throws Exception {
        return appeler(enseignant, post(JURYS + "/" + id + "/ouvrir"), null);
    }

    private ResultActions signer(String id) throws Exception {
        return appeler(enseignant, post(JURYS + "/" + id + "/signer"), null);
    }

    private ResultActions publier(String id, LocalDateTime le) throws Exception {
        return appeler(responsable, post(JURYS + "/" + id + "/publier"), le == null ? Map.of() : Map.of("le", le.withNano(0).toString()));
    }

    private ResultActions decider(String id, UUID inscription, String decision, String motif) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("inscriptionId", inscription, "decision", decision));
        dto.put("motif", motif);
        return appeler(responsable, put(JURYS + "/" + id + "/decisions"), dto);
    }

    private ResultActions points(String id, UUID inscription, double points, String motif) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("inscriptionId", inscription, "points", points,
                "ueId", jdbc.queryForObject("SELECT ue_id FROM univ_ec WHERE id = ?", UUID.class, ec)));
        dto.put("motif", motif);
        return appeler(responsable, put(JURYS + "/" + id + "/points"), dto);
    }

    private String pv(String jury) {
        return jdbc.queryForObject("SELECT id::text FROM univ_pv WHERE jury_id = ?::uuid AND en_vigueur", String.class, jury);
    }

    private ResultActions releves(String pv, boolean anneeEntiere, UUID... inscriptions) throws Exception {
        return appeler(scolarite, post(API + "/releves"), Map.of("pvId", pv, "annee", anneeEntiere, "inscriptionIds", List.of(inscriptions)));
    }

    /** Un devoir et un examen de même note pour chacun, verrouillés. */
    private void noter(String awa, String bah) throws Exception {
        for (String type : List.of("DEVOIR", "EXAMEN")) {
            epreuve(type, PASSE);
            saisir(idEpreuve(type), note(inscriptionAwa, awa), note(inscriptionBah, bah));
        }
        controle(responsable, "verrouiller", 1).andExpect(status().isOk());
    }

    private void epreuve(String type, LocalDate date) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("type", type, "intitule", type, "date", date.toString(), "bareme", 20));
        dto.put("poids", "RATTRAPAGE".equals(type) ? null : 100);
        appeler(enseignant, post(EVALUATIONS + "/cours/" + annee + "/" + ec + "/epreuves"), dto).andExpect(status().isCreated());
    }

    private String idEpreuve(String type) {
        return jdbc.queryForObject("SELECT id::text FROM univ_evaluation WHERE annee_id = ? AND type = ?", String.class, annee, type);
    }

    private static Map<String, Object> note(UUID inscription, String valeur) {
        return Map.of("inscriptionId", inscription, "version", 0, "etat", "NOTE", "valeur", valeur);
    }

    @SafeVarargs
    private void saisir(String epreuve, Map<String, Object>... notes) throws Exception {
        assertThat(lireCorps(appeler(enseignant, put(EVALUATIONS + "/epreuves/" + epreuve + "/notes"), Map.of("notes", List.of(notes))).andExpect(status().isOk())).get("refus")).isEmpty();
    }

    private ResultActions controle(String jeton, String action, int session) throws Exception {
        return appeler(jeton, post(EVALUATIONS + "/cours/" + annee + "/" + ec + "/" + action), Map.of("session", session, "motif", "Erreur de saisie"));
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private static String pdf(ResultActions reponse) throws Exception {
        try (PDDocument document = PDDocument.load(reponse.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
