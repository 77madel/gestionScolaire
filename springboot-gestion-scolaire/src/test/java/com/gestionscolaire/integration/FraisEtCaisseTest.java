package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.frais.CaisseJourneeService;
import com.gestionscolaire.frais.RappelEcheanceService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Frais, réductions, reçus, caisse du jour et rappels des écoles (cahier V2, FRA-01 à FRA-11), de bout en bout. */
@Sql(scripts = "/donnees/ecole-c.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class FraisEtCaisseTest extends BaseIntegrationTest {

    private static final String C = "ec0c0000-0000-0000-0000-0000000";
    private static final String ECOLE = C + "0e7ab", ANNEE = C + "a0001", NIVEAU = C + "b0008";
    private static final String DIRECTION = "direction.c", ADJOINT = "adjoint.c", SECRETAIRE = "secretaire.c", ECONOME = "econome.c", MAITRE = "maitre.c";
    private static final LocalDate JOUR = LocalDate.now();
    private static final String FRAIS = "/api/paiements-scolarite";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RappelEcheanceService rappels;
    @Autowired private CaisseJourneeService caisses;
    private final Map<String, String> jetons = new ConcurrentHashMap<>();
    private String classe;

    /** Une classe neuve et des caisses vides : inscription 10 000, scolarité 90 000 en trois tranches, tenue 5 000. */
    @BeforeEach
    void preparer() throws Exception {
        jdbc.update("UPDATE paiement_scolarite SET caisse_id = NULL WHERE etablissement_id = ?::uuid", ECOLE);
        jdbc.update("DELETE FROM caisse_journee WHERE etablissement_id = ?::uuid", ECOLE);
        jdbc.update("DELETE FROM reglage_frais WHERE etablissement_id = ?::uuid", ECOLE);
        classe = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?, 45, ?::uuid)",
                classe, NIVEAU, ANNEE, "8e " + classe.substring(0, 6), ECOLE);
        corps(200, PUT, "/api/tarifs-scolarite", ECONOME, tarif(90000));
    }

    // --- Tarifs ---

    @Test
    void lesTranchesFontToujoursLaScolarite() throws Exception {
        assertThat(texte(409, PUT, "/api/tarifs-scolarite", ECONOME, tarif(95000))).contains("égales");
        appel(403, PUT, "/api/tarifs-scolarite", SECRETAIRE, tarif(90000));
        JsonNode tarif = tarifDeLaClasse();
        assertThat(tarif.get("tranches")).hasSize(3);
        assertThat(tarif.get("annexes").get(0).get("type").asText()).isEqualTo("TENUE");
        // Enregistrer deux fois ne double rien.
        corps(200, PUT, "/api/tarifs-scolarite", ECONOME, tarif(90000));
        assertThat(tarifDeLaClasse().get("tranches")).hasSize(3);
        appel(204, DELETE, "/api/tarifs-scolarite/" + tarif.get("id").asText(), ECONOME, null);
        assertThat(situation(eleve("VALIDE")).get("grilleTarifaireAbsente").asBoolean()).isTrue();
    }

    // --- Encaisser ---

    @Test
    void uneSommeSePartageEtLesRecusSeSuivent() throws Exception {
        String eleve = eleve("VALIDE");
        JsonNode premier = encaisser(201, SECRETAIRE, eleve, 45000, "ESPECES", null);
        assertThat(premier.get("parts")).hasSize(3);
        JsonNode second = encaisser(201, SECRETAIRE, eleve, 10000, "ESPECES", null);
        assertThat(numero(second)).isEqualTo(numero(premier) + 1);
        assertThat(texte(409, POST, FRAIS, SECRETAIRE, paiement(eleve, 50001, "ESPECES", null))).contains("50 000");
        // Une tentative refusée ne laisse pas de trou dans les numéros.
        assertThat(numero(encaisser(201, SECRETAIRE, eleve, 50000, "ESPECES", null))).isEqualTo(numero(second) + 1);
        assertThat(situation(eleve).get("resteAPayer").asInt()).isZero();
        assertThat(corps(200, GET, FRAIS + "/recherche?numero=" + numero(second), SECRETAIRE, null).toString()).contains(second.get("id").asText());
    }

    @Test
    void uneTransactionMobileNeSEnregistrePasDeuxFois() throws Exception {
        String reference = "OM" + UUID.randomUUID().toString().substring(0, 8);
        assertThat(texte(409, POST, FRAIS, SECRETAIRE, paiement(eleve("VALIDE"), 5000, "ORANGE_MONEY", null))).contains("transaction");
        JsonNode recu = encaisser(201, SECRETAIRE, eleve("VALIDE"), 5000, "ORANGE_MONEY", reference);
        assertThat(texte(409, POST, FRAIS, SECRETAIRE, paiement(eleve("VALIDE"), 5000, "ORANGE_MONEY", reference.toLowerCase()))).contains(recu.get("numeroRecu").asText());
    }

    @Test
    void lesEspecesDHierNePassentPasParLeSecretariat() throws Exception {
        String eleve = eleve("VALIDE");
        Map<String, Object> hier = new HashMap<>(paiement(eleve, 5000, "ESPECES", null));
        hier.put("datePaiement", JOUR.minusDays(1).toString());
        appel(409, POST, FRAIS, SECRETAIRE, hier);
        appel(201, POST, FRAIS, DIRECTION, hier);
        assertThat(corps(200, GET, "/api/caisses/mienne", DIRECTION, null).get("aujourdhui").isNull()).isTrue();
    }

    @Test
    void leRecuSeReimprimeEnDuplicataEtSeVerifie() throws Exception {
        JsonNode recu = encaisser(201, SECRETAIRE, eleve("EN_ATTENTE"), 10000, "CHEQUE", "CH-1");
        String adresse = FRAIS + "/" + recu.get("id").asText();
        assertThat(pdf(adresse + "/recu/pdf", SECRETAIRE)).doesNotContain("DUPLICATA").contains("en attente de validation").contains("CH-1").contains(recu.get("numeroRecu").asText());
        assertThat(pdf(adresse + "/recu/pdf", SECRETAIRE)).contains("DUPLICATA");
        String code = jdbc.queryForObject("SELECT code_verification FROM paiement_scolarite WHERE id = ?::uuid", String.class, recu.get("id").asText());
        JsonNode verifie = corps(200, GET, "/api/public/recus-scolarite/" + code, null, null);
        assertThat(verifie.get("valable").asBoolean()).isTrue();
        assertThat(verifie.get("eleve").asText()).isEqualTo("Ali C.");
        appel(404, GET, "/api/public/recus-scolarite/inconnu", null, null);
        appel(200, POST, adresse + "/annulation", SECRETAIRE, Map.of("motif", "Chèque refusé"));
        appel(200, POST, adresse + "/annulation/accepter", DIRECTION, null);
        assertThat(corps(200, GET, "/api/public/recus-scolarite/" + code, null, null).get("valable").asBoolean()).isFalse();
    }

    @Test
    void lArgentDUneInscriptionRefuseeSeRendParUneAutrePersonne() throws Exception {
        String eleve = eleve("EN_ATTENTE");
        JsonNode recu = encaisser(201, DIRECTION, eleve, 10000, "ESPECES", null);
        String adresse = FRAIS + "/" + recu.get("id").asText() + "/remboursement";
        Map<String, Object> rendre = Map.of("decision", "RENDU", "mode", "ESPECES", "motif", "Dossier refusé");
        appel(409, POST, adresse, ADJOINT, rendre);
        jdbc.update("UPDATE inscription SET statut = 'REJETE' WHERE eleve_id = ?::uuid", eleve);
        assertThat(texte(200, GET, FRAIS + "/a-decider", ADJOINT, null)).contains(recu.get("numeroRecu").asText());
        appel(403, POST, adresse, SECRETAIRE, rendre);
        appel(409, POST, adresse, DIRECTION, rendre);
        appel(200, POST, adresse, ADJOINT, rendre);
        appel(409, POST, adresse, ADJOINT, rendre);
        assertThat(corps(200, GET, "/api/caisses/mienne", DIRECTION, null).get("aujourdhui").get("attendu").asInt()).isZero();
    }

    // --- Réductions ---

    @Test
    void uneReductionDemandeeNeCompteQuUneFoisAccordee() throws Exception {
        String eleve = eleve("VALIDE");
        appel(409, POST, "/api/remises-scolarite", SECRETAIRE, remise(eleve, "REMISE", 90001, null));
        JsonNode demande = corps(201, POST, "/api/remises-scolarite", SECRETAIRE, remise(eleve, "REMISE", 30000, null));
        assertThat(demande.get("statut").asText()).isEqualTo("DEMANDEE");
        assertThat(situation(eleve).get("montantDuTotal").asInt()).isEqualTo(105000);
        String adresse = "/api/remises-scolarite/" + demande.get("id").asText();
        appel(403, POST, adresse + "/accorder", SECRETAIRE, null);
        appel(200, POST, adresse + "/accorder", DIRECTION, null);
        assertThat(situation(eleve).get("montantDuTotal").asInt()).isEqualTo(75000);
        appel(409, POST, adresse + "/refuser", DIRECTION, Map.of("motif", "Trop tard"));
        appel(200, POST, adresse + "/retirer", DIRECTION, Map.of("motif", "Erreur"));
        assertThat(situation(eleve).get("montantDuTotal").asInt()).isEqualTo(105000);
    }

    @Test
    void lEtatPaieSaPartSansToucherAuCompteDeLaFamille() throws Exception {
        String eleve = eleve("VALIDE");
        appel(409, POST, "/api/remises-scolarite", DIRECTION, remise(eleve, "ETAT", 60000, null));
        JsonNode etat = corps(201, POST, "/api/remises-scolarite", DIRECTION, remise(eleve, "ETAT", 60000, "Académie de Kayes"));
        Map<String, Object> versement = new HashMap<>(paiement(eleve, 60001, "VIREMENT", "VIR-1"));
        versement.put("priseEnChargeId", etat.get("id").asText());
        appel(409, POST, FRAIS, SECRETAIRE, versement);
        versement.put("montant", 40000);
        assertThat(corps(201, POST, FRAIS, SECRETAIRE, versement).get("organisme").asText()).isEqualTo("Académie de Kayes");
        JsonNode s = situation(eleve);
        assertThat(s.get("resteAPayer").asInt()).isEqualTo(45000);
        assertThat(s.get("prisesEnCharge").get(0).get("reste").asInt()).isEqualTo(20000);
        appel(409, POST, "/api/remises-scolarite/" + etat.get("id").asText() + "/retirer", DIRECTION, Map.of("motif", "Erreur"));
        assertThat(corps(200, GET, "/api/remises-scolarite/annee/" + ANNEE, ECONOME, null).toString()).contains("Académie de Kayes");
    }

    @Test
    void laFratrieEstReconnueParLeResponsableCommun() throws Exception {
        corps(200, PUT, FRAIS + "/reglages", ECONOME, reglages(false, false, 10));
        String aine = eleve("VALIDE"), cadet = eleve("VALIDE"), mere = parent(aine);
        jdbc.update("INSERT INTO eleve_tuteur (eleve_id, tuteur_id, lien_parente, tuteur_principal, etablissement_id) SELECT ?::uuid, tuteur_id, 'Mère', true, etablissement_id FROM eleve_tuteur WHERE eleve_id = ?::uuid", cadet, aine);
        JsonNode r = corps(200, GET, "/api/remises-scolarite?inscriptionId=" + inscription(cadet), SECRETAIRE, null);
        assertThat(r.get("fratrie")).hasSize(1);
        assertThat(r.get("proposition").asInt()).isEqualTo(9000);
        assertThat(mere).isNotBlank();
    }

    @Test
    void laDirectionConvientDUnEcheancierAvecUneFamille() throws Exception {
        String eleve = eleve("VALIDE"), adresse = FRAIS + "/echeancier/" + inscription(eleve);
        assertThat(situation(eleve).get("enRetard").asBoolean()).isTrue();
        appel(409, PUT, adresse, DIRECTION, Map.of("tranches", List.of(tranche("Tout", 10, 80000))));
        appel(403, PUT, adresse, SECRETAIRE, Map.of("tranches", List.of(tranche("Tout", 10, 90000))));
        JsonNode s = corps(200, PUT, adresse, DIRECTION, Map.of("tranches", List.of(tranche("Première", 10, 50000), tranche("Seconde", 40, 40000))));
        assertThat(s.get("echeancierConvenu").asBoolean()).isTrue();
        assertThat(s.get("exigible").asInt()).isEqualTo(15000);
        assertThat(corps(200, DELETE, adresse, DIRECTION, null).get("echeancierConvenu").asBoolean()).isFalse();
    }

    // --- Caisse ---

    @Test
    void laCaisseSeComptePuisSeControleParUneAutrePersonne() throws Exception {
        String eleve = eleve("VALIDE");
        encaisser(201, SECRETAIRE, eleve, 20000, "ESPECES", null);
        encaisser(201, SECRETAIRE, eleve, 7000, "CHEQUE", "CH-2");
        JsonNode mienne = corps(200, GET, "/api/caisses/mienne", SECRETAIRE, null);
        assertThat(mienne.get("aujourdhui").get("attendu").asInt()).isEqualTo(20000);
        assertThat(mienne.get("autres")).hasSizeGreaterThanOrEqualTo(1);
        String caisse = "/api/caisses/" + mienne.get("aujourdhui").get("id").asText();
        assertThat(texte(409, POST, caisse + "/compter", SECRETAIRE, Map.of("compte", 19500))).contains("écart");
        appel(404, POST, caisse + "/compter", ECONOME, Map.of("compte", 20000));
        appel(200, POST, caisse + "/compter", SECRETAIRE, Map.of("compte", 19500, "justification", "Erreur de monnaie"));
        assertThat(texte(409, POST, FRAIS, SECRETAIRE, paiement(eleve, 1000, "ESPECES", null))).contains("déjà comptée");
        encaisser(201, SECRETAIRE, eleve, 1000, "VIREMENT", "V-1");

        appel(403, POST, caisse + "/valider", SECRETAIRE, null);
        appel(403, GET, "/api/caisses?debut=" + JOUR + "&fin=" + JOUR, ECONOME, null);
        appel(200, POST, caisse + "/renvoyer", DIRECTION, Map.of("motif", "Recompter"));
        assertThat(texte(200, GET, "/api/caisses/mienne", SECRETAIRE, null)).contains("Recompter");
        appel(200, POST, caisse + "/compter", SECRETAIRE, Map.of("compte", 20000));
        JsonNode validee = corps(200, POST, caisse + "/valider", DIRECTION, null);
        assertThat(validee.get("ecart").asInt()).isZero();
        assertThat(validee.get("valideePar").asText()).isEqualTo("Awa Sidibé");
        appel(409, POST, caisse + "/reprendre", SECRETAIRE, null);
        assertThat(pdf(caisse + "/pdf", SECRETAIRE)).contains("ÉTAT DE CAISSE").contains("Rokia Konaté").contains("Awa Sidibé");
        appel(404, GET, caisse, ECONOME, null);
    }

    @Test
    void laDirectionNeControlePasSaPropreCaisse() throws Exception {
        encaisser(201, DIRECTION, eleve("VALIDE"), 5000, "ESPECES", null);
        String caisse = "/api/caisses/" + corps(200, GET, "/api/caisses/mienne", DIRECTION, null).get("aujourdhui").get("id").asText();
        appel(200, POST, caisse + "/compter", DIRECTION, Map.of("compte", 5000));
        assertThat(texte(409, POST, caisse + "/valider", DIRECTION, null)).contains("autre personne");
        appel(200, POST, caisse + "/valider", ADJOINT, null);
    }

    @Test
    void uneAnnulationFaitRecompterMaisNeToucheJamaisUneCaisseControlee() throws Exception {
        String eleve = eleve("VALIDE");
        JsonNode premier = encaisser(201, SECRETAIRE, eleve, 5000, "ESPECES", null), second = encaisser(201, SECRETAIRE, eleve, 6000, "ESPECES", null);
        String caisse = "/api/caisses/" + corps(200, GET, "/api/caisses/mienne", SECRETAIRE, null).get("aujourdhui").get("id").asText();
        appel(200, POST, caisse + "/compter", SECRETAIRE, Map.of("compte", 11000));
        annuler(premier);
        JsonNode rouverte = corps(200, GET, "/api/caisses/mienne", SECRETAIRE, null).get("aujourdhui");
        assertThat(rouverte.get("statut").asText()).isEqualTo("OUVERTE");
        assertThat(rouverte.get("attendu").asInt()).isEqualTo(6000);
        appel(200, POST, caisse + "/compter", SECRETAIRE, Map.of("compte", 6000));
        appel(200, POST, caisse + "/valider", DIRECTION, null);
        annuler(second);
        assertThat(corps(200, GET, caisse, DIRECTION, null).get("caisse").get("attendu").asInt()).isEqualTo(6000);
    }

    @Test
    void leComptageDeLaVeillePeutEtreExige() throws Exception {
        String eleve = eleve("VALIDE");
        encaisser(201, SECRETAIRE, eleve, 5000, "ESPECES", null);
        jdbc.update("UPDATE caisse_journee SET jour = jour - 1 WHERE etablissement_id = ?::uuid", ECOLE);
        assertThat(corps(200, GET, "/api/caisses/mienne", SECRETAIRE, null).get("aCompter")).hasSize(1);
        TenantContext.set(UUID.fromString(ECOLE));
        caisses.rappelerLeComptage();
        TenantContext.clear();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_interne WHERE titre = 'Caisse à compter' AND etablissement_id = ?::uuid", Long.class, ECOLE)).isPositive();
        corps(200, PUT, FRAIS + "/reglages", ECONOME, reglages(false, true, 0));
        assertThat(texte(409, POST, FRAIS, SECRETAIRE, paiement(eleve, 5000, "ESPECES", null))).contains("Comptez d'abord");
        corps(200, PUT, FRAIS + "/reglages", ECONOME, reglages(false, false, 0));
        encaisser(201, SECRETAIRE, eleve, 5000, "ESPECES", null);
    }

    // --- Ensemble ---

    @Test
    void lesImpayesEtLesEcrituresSExportent() throws Exception {
        String eleve = eleve("VALIDE");
        JsonNode recu = encaisser(201, SECRETAIRE, eleve, 12000, "CHEQUE", "=CH;3");
        annuler(recu);
        appel(403, GET, FRAIS + "/comptes?anneeScolaireId=" + ANNEE, SECRETAIRE, null);
        JsonNode comptes = corps(200, GET, FRAIS + "/comptes?anneeScolaireId=" + ANNEE, ECONOME, null);
        assertThat(comptes.findValuesAsText("eleveId")).contains(eleve);
        try (var classeur = WorkbookFactory.create(new ByteArrayInputStream(appel(200, GET, FRAIS + "/impayes/excel?anneeScolaireId=" + ANNEE + "&classeId=" + classe, ECONOME, null).getContentAsByteArray()))) {
            assertThat(classeur.getSheetAt(0).getRow(1).getCell(6).getNumericCellValue()).isEqualTo(105000);
        }
        String csv = texte(200, GET, FRAIS + "/ecritures?debut=" + JOUR + "&fin=" + JOUR + "&csv=true", ECONOME, null);
        assertThat(csv).contains(recu.get("numeroRecu").asText()).contains("Annulation").contains(";-10000\r\n").contains("\"'=CH;3\"");
        appel(200, GET, FRAIS + "/ecritures?debut=" + JOUR + "&fin=" + JOUR, ECONOME, null);
        appel(409, GET, FRAIS + "/ecritures?debut=" + JOUR + "&fin=" + JOUR.minusDays(1), ECONOME, null);
        assertThat(corps(200, GET, FRAIS + "/statistiques?anneeScolaireId=" + ANNEE, ECONOME, null).get("recettesParType").isArray()).isTrue();
    }

    @Test
    void seulsLesParentsVoientLesFraisDeLeurEnfant() throws Exception {
        String eleve = eleve("VALIDE"), autre = eleve("VALIDE"), mere = parent(eleve);
        JsonNode recu = encaisser(201, SECRETAIRE, eleve, 5000, "ESPECES", null);
        appel(200, GET, FRAIS + "/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, mere, null);
        appel(200, GET, FRAIS + "?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, mere, null);
        assertThat(pdf(FRAIS + "/" + recu.get("id").asText() + "/recu/pdf", mere)).contains("DUPLICATA");
        appel(403, GET, FRAIS + "/situation?eleveId=" + autre + "&anneeScolaireId=" + ANNEE, mere, null);
        for (String fermee : List.of("/comptes?anneeScolaireId=" + ANNEE, "/statistiques?anneeScolaireId=" + ANNEE, "/recherche?numero=1", "/reglages", "/a-decider",
                "/impayes/excel?anneeScolaireId=" + ANNEE, "/ecritures?debut=" + JOUR + "&fin=" + JOUR)) {
            appel(403, GET, FRAIS + fermee, mere, null);
        }
        appel(403, GET, FRAIS + "/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, MAITRE, null);
        String login = compte("ELEVE");
        jdbc.update("UPDATE eleve SET utilisateur_id = (SELECT id FROM utilisateur WHERE login = ?) WHERE id = ?::uuid", login, eleve);
        appel(403, GET, FRAIS + "/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, login, null);
    }

    @Test
    void lesRappelsPartentUneFoisEtSArretentQuandCEstPaye() throws Exception {
        String eleve = eleve("VALIDE"), mere = parent(eleve), paye = eleve("VALIDE"), autre = parent(paye);
        Map<String, Object> tarif = new HashMap<>(tarif(90000));
        tarif.put("tranches", List.of(tranche("Première", 0, 90000)));
        corps(200, PUT, "/api/tarifs-scolarite", ECONOME, tarif);
        encaisser(201, SECRETAIRE, paye, 105000, "VIREMENT", "V-2");
        rappeler();
        assertThat(messages(mere)).isZero();
        corps(200, PUT, FRAIS + "/reglages", ECONOME, reglages(true, false, 0));
        rappeler();
        rappeler();
        assertThat(messages(mere)).isEqualTo(1);
        assertThat(messages(autre)).isZero();
        assertThat(corps(200, PUT, FRAIS + "/rappels/" + inscription(eleve) + "?suspendus=true", ECONOME, null).get("rappelsSuspendus").asBoolean()).isTrue();
    }

    // --- Données ---

    private void rappeler() {
        TenantContext.set(UUID.fromString(ECOLE));
        rappels.rappeler();
        TenantContext.clear();
    }

    private long messages(String login) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification_interne n JOIN utilisateur u ON u.id = n.destinataire_utilisateur_id WHERE u.login = ? AND n.titre = 'Frais de scolarité'", Long.class, login);
    }

    private static Map<String, Object> reglages(boolean rappels, boolean comptage, int fratrie) {
        return Map.of("rappelsActifs", rappels, "rappelAvantJours", 7, "rappelApresJours", 7, "confirmerPaiement", false, "comptageExige", comptage, "fratriePourcentage", fratrie);
    }

    private Map<String, Object> tarif(int scolarite) {
        return Map.of("classeId", classe, "anneeScolaireId", ANNEE, "montantFraisInscription", 10000, "montantScolariteAnnuelle", scolarite,
                "annexes", List.of(Map.of("type", "TENUE", "montant", 5000)), "tranches", List.of(tranche("Première", -20, 30000), tranche("Deuxième", 30, 30000), tranche("Troisième", 90, 30000)));
    }

    private static Map<String, Object> tranche(String libelle, int jours, int montant) {
        return Map.of("libelle", libelle, "dateEcheance", JOUR.plusDays(jours).toString(), "montant", montant);
    }

    private JsonNode tarifDeLaClasse() throws Exception {
        for (JsonNode t : corps(200, GET, "/api/tarifs-scolarite?anneeScolaireId=" + ANNEE, ECONOME, null)) {
            if (classe.equals(t.get("classeId").asText())) {
                return t;
            }
        }
        throw new AssertionError("Tarif introuvable");
    }

    private Map<String, Object> remise(String eleve, String type, int montant, String organisme) {
        Map<String, Object> corps = new HashMap<>(Map.of("inscriptionId", inscription(eleve), "type", type, "frais", "TRANCHE_SCOLARITE", "montant", montant, "motif", "Cas social"));
        corps.put("organisme", organisme);
        return corps;
    }

    private static Map<String, Object> paiement(String eleve, int montant, String mode, String reference) {
        Map<String, Object> corps = new HashMap<>(Map.of("eleveId", eleve, "anneeScolaireId", ANNEE, "montant", montant, "mode", mode, "datePaiement", JOUR.toString()));
        corps.put("reference", reference);
        return corps;
    }

    private JsonNode encaisser(int attendu, String login, String eleve, int montant, String mode, String reference) throws Exception {
        return corps(attendu, POST, FRAIS, login, paiement(eleve, montant, mode, reference));
    }

    private void annuler(JsonNode recu) throws Exception {
        String adresse = FRAIS + "/" + recu.get("id").asText() + "/annulation";
        appel(200, POST, adresse, SECRETAIRE, Map.of("motif", "Erreur"));
        appel(200, POST, adresse + "/accepter", DIRECTION, null);
    }

    private static int numero(JsonNode recu) {
        String numero = recu.get("numeroRecu").asText();
        return Integer.parseInt(numero.substring(numero.lastIndexOf('-') + 1));
    }

    private JsonNode situation(String eleve) throws Exception {
        return corps(200, GET, FRAIS + "/situation?eleveId=" + eleve + "&anneeScolaireId=" + ANNEE, DIRECTION, null);
    }

    private String eleve(String statut) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO eleve (id, matricule, nom, prenom, date_naissance, sexe, statut_scolarite, statut_dossier, date_inscription_initiale, etablissement_id) "
                + "VALUES (?::uuid, ?, 'Cissé', 'Ali', '2013-01-01', 'M', 'ACTIF', ?, '2026-10-01', ?::uuid)", id, "F-" + id.substring(0, 8), statut, ECOLE);
        jdbc.update("INSERT INTO inscription (id, eleve_id, classe_id, annee_scolaire_id, type, date_inscription, statut, etablissement_id) "
                + "VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?::uuid, 'NOUVELLE', '2026-10-01', ?, ?::uuid)", id, classe, ANNEE, statut, ECOLE);
        return id;
    }

    private String inscription(String eleve) {
        return jdbc.queryForObject("SELECT id::text FROM inscription WHERE eleve_id = ?::uuid", String.class, eleve);
    }

    private String compte(String role) {
        String login = "f" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id) "
                + "SELECT gen_random_uuid(), 'Traoré', 'Fanta', ?, mot_de_passe_hash, ?, TRUE, now(), etablissement_id FROM utilisateur WHERE login = ?", login, role, MAITRE);
        return login;
    }

    private String parent(String eleve) {
        String login = compte("PARENT");
        jdbc.update("INSERT INTO tuteur (nom, prenom, telephone, utilisateur_id, etablissement_id) SELECT 'Traoré', 'Fanta', '70000000', id, etablissement_id FROM utilisateur WHERE login = ?", login);
        jdbc.update("INSERT INTO eleve_tuteur (eleve_id, tuteur_id, lien_parente, tuteur_principal, etablissement_id) SELECT ?::uuid, t.id, 'Mère', true, t.etablissement_id FROM tuteur t "
                + "JOIN utilisateur u ON u.id = t.utilisateur_id WHERE u.login = ?", eleve, login);
        return login;
    }

    // --- Appels ---

    private String pdf(String adresse, String login) throws Exception {
        try (PDDocument document = PDDocument.load(appel(200, GET, adresse, login, null).getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }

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
