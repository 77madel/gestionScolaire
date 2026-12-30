package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Notes, espèces et inscriptions saisies sans réseau, puis envoyées (cahier V2, NOT-01, section 8, règle 28). */
class SansInternetTest extends EcoleNeuveTest {

    private static final String CAISSE = "/api/caisses/sans-internet", NOTES = "/api/notes/feuilles", FICHES = "/api/inscriptions/sans-internet";

    private String classe, awa, bakary;

    @BeforeEach
    void preparer() {
        classe = classe("7e A", 40);
        awa = eleve(classe, "Coulibaly", "Awa", "F");
        bakary = eleve(classe, "Diarra", "Bakary", "M");
        jdbc.update("INSERT INTO grille_tarifaire (id, niveau_id, annee_scolaire_id, montant_frais_inscription, montant_scolarite_annuelle, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 10000, 40000, ?::uuid)",
                niveau, annee, ecole);
    }

    // --- Notes ---

    private String evaluation(String enseignant, String matiere, LocalDate limite) {
        String periode = id(), id = id();
        jdbc.update("INSERT INTO periode (id, annee_scolaire_id, libelle, date_debut, date_fin, date_limite_saisie_notes, etablissement_id) VALUES (?::uuid, ?::uuid, '1er trimestre', ?, ?, ?, ?::uuid)",
                periode, annee, debutAnnee, LocalDate.now().plusDays(30), limite, ecole);
        jdbc.update("INSERT INTO evaluation (id, matiere_id, classe_id, enseignant_id, periode_id, type_evaluation, date, bareme, coefficient, etablissement_id) "
                + "VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?::uuid, 'DEVOIR', ?, 20, 1, ?::uuid)", id, matiere, classe, enseignant, periode, LocalDate.now(), ecole);
        return id;
    }

    private static Map<String, Object> note(String eleve, Object avant, Object valeur) {
        Map<String, Object> n = new HashMap<>();
        n.put("eleveId", eleve);
        n.put("avant", cellule(avant));
        n.put("note", cellule(valeur));
        return n;
    }

    private static Map<String, Object> cellule(Object valeur) {
        return valeur == null ? null : Map.of("statut", "NOTE", "valeur", valeur);
    }

    private JsonNode envoyer(String evaluation, String login, boolean remplacer, List<Map<String, Object>> notes) throws Exception {
        return corps(200, POST, NOTES + "/" + evaluation, login, Map.of("notes", notes, "remplacer", remplacer));
    }

    @Test
    void lesNotesSEnvoientSansJamaisEcraserCellesDUnAutre() throws Exception {
        String maitre = enseignant("Moussa", "Keïta"), matiere = matiere("Mathématiques", 4);
        affecter(maitre, classe, matiere, 4);
        String evaluation = evaluation(maitre, matiere, LocalDate.now().plusDays(5)), login = loginDe(maitre);
        JsonNode feuilles = corps(200, GET, NOTES, login, null);
        assertThat(feuilles.get("classes").get(0).get("eleves")).hasSize(2);
        assertThat(feuilles.get("feuilles").get(0).get("ouverte").asBoolean()).isTrue();

        List<Map<String, Object>> saisies = List.of(note(awa, null, 12.5), note(bakary, null, 8));
        assertThat(envoyer(evaluation, login, false, saisies).get("conflits")).isEmpty();
        // Le même envoi une deuxième fois ne change rien.
        assertThat(envoyer(evaluation, login, false, saisies).get("conflits")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM note WHERE evaluation_id = ?::uuid", Integer.class, evaluation)).isEqualTo(2);

        // La direction corrige pendant que l'enseignant est sans réseau : sa note attend un choix, l'autre passe.
        envoyer(evaluation, direction, false, List.of(note(awa, 12.5, 14)));
        JsonNode reponse = envoyer(evaluation, login, false, List.of(note(awa, 12.5, 11), note(bakary, 8, 9)));
        assertThat(reponse.get("conflits")).hasSize(1);
        assertThat(reponse.get("conflits").get(0).get("actuelle").get("valeur").asDouble()).isEqualTo(14);
        assertThat(reponse.get("conflits").get(0).get("par").asText()).isEqualTo("Awa Sidibé");
        assertThat(reponse.get("feuille").get("notes").get(bakary).get("valeur").asDouble()).isEqualTo(9);
        assertThat(envoyer(evaluation, login, true, List.of(note(awa, 12.5, 11))).get("feuille").get("notes").get(awa).get("valeur").asDouble()).isEqualTo(11);
        assertThat(envoyer(evaluation, login, false, List.of(note(awa, 11, null))).get("feuille").get("notes").has(awa)).isFalse();
    }

    @Test
    void uneNoteImpossibleRevientAvecSaRaison() throws Exception {
        String maitre = enseignant("Moussa", "Keïta"), autre = enseignant("Oumar", "Sow"), matiere = matiere("Français", 4);
        affecter(maitre, classe, matiere, 4);
        String evaluation = evaluation(maitre, matiere, LocalDate.now().plusDays(5));
        String ailleurs = eleve(classe("7e B", 40), "Traoré", "Issa", "M");
        JsonNode conflits = envoyer(evaluation, loginDe(maitre), true, List.of(note(awa, null, 21), note(ailleurs, null, 10))).get("conflits");
        assertThat(conflits.toString()).contains("notée sur 20").contains("plus dans la classe");
        appel(403, POST, NOTES + "/" + evaluation, loginDe(autre), Map.of("notes", List.of(note(awa, null, 10))));
        appel(403, GET, NOTES, parent(awa), null);
        jdbc.update("UPDATE periode SET date_limite_saisie_notes = ? WHERE etablissement_id = ?::uuid", LocalDate.now().minusDays(1), ecole);
        assertThat(texte(409, POST, NOTES + "/" + evaluation, loginDe(maitre), Map.of("notes", List.of(note(awa, null, 10))))).contains("délai");
    }

    // --- Caisse ---

    private JsonNode poste(String appareil, String login) throws Exception {
        return corps(200, POST, CAISSE + "/preparer", login, Map.of("appareil", appareil, "nom", "Téléphone"));
    }

    private Map<String, Object> recu(String appareil, int numero, String eleve, int montant, LocalDateTime saisiLe) {
        return new HashMap<>(Map.of("id", id(), "appareil", appareil, "numero", numero, "eleveId", eleve, "eleveNom", "Awa Coulibaly", "anneeScolaireId", annee, "montant", montant, "saisiLe", saisiLe.toString()));
    }

    @Test
    void chaqueAppareilASaSerieEtSesRecusEntrentUneSeuleFois() throws Exception {
        String secretaire = compte("SECRETARIAT", "Kadia", "Touré"), un = id(), deux = id();
        JsonNode pret = poste(un, secretaire);
        assertThat(pret.get("serie").asText()).isEqualTo("A");
        assertThat(pret.get("eleves")).hasSize(2);
        assertThat(pret.get("eleves").get(0).get("reste").asInt()).isEqualTo(50000);
        assertThat(poste(deux, direction).get("serie").asText()).isEqualTo("B");

        LocalDateTime hier = LocalDate.now().minusDays(1).atTime(10, 0);
        Map<String, Object> recu = recu(un, 1, awa, 20000, hier);
        // Deux envois en même temps : un seul paiement.
        ExecutorService fils = Executors.newFixedThreadPool(2);
        try {
            for (Future<JsonNode> f : fils.invokeAll(List.<Callable<JsonNode>>of(() -> corps(200, POST, CAISSE, secretaire, recu), () -> corps(200, POST, CAISSE, secretaire, recu)))) {
                assertThat(f.get().get("statut").asText()).isEqualTo("ENREGISTRE");
            }
        } finally {
            fils.shutdown();
        }
        assertThat(jdbc.queryForList("SELECT numero_recu FROM paiement_scolarite WHERE eleve_id = ?::uuid", String.class, awa)).containsExactly("RECU-" + hier.getYear() + "-A-0001");
        // L'argent entre dans la caisse du jour où il a été reçu, qui reste à compter.
        JsonNode caisse = corps(200, GET, "/api/caisses/mienne", secretaire, null);
        assertThat(caisse.get("aCompter").get(0).get("attendu").asInt()).isEqualTo(20000);
        assertThat(caisse.get("aujourdhui").isNull()).isTrue();
        // La série normale ne saute aucun numéro.
        jdbc.update("UPDATE caisse_journee SET statut = 'COMPTEE', attendu = 20000, compte = 20000, comptee_le = now() WHERE etablissement_id = ?::uuid", ecole);
        assertThat(corps(201, POST, "/api/paiements-scolarite", secretaire, Map.of("eleveId", awa, "anneeScolaireId", annee, "montant", 1000, "mode", "ESPECES", "datePaiement", LocalDate.now().toString()))
                .get("numeroRecu").asText()).endsWith("-0001").doesNotContain("-A-");
        // Un reçu arrivé après le comptage rouvre la caisse de ce jour-là.
        corps(200, POST, CAISSE, secretaire, recu(un, 3, bakary, 5000, hier));
        assertThat(corps(200, GET, "/api/caisses/mienne", secretaire, null).get("aCompter").get(0).get("motifRenvoi").asText()).contains("A-0003");
        // Le numéro sauté se voit.
        assertThat(corps(200, GET, CAISSE, direction, null).get("postes").get(0).get("manquants").toString()).isEqualTo("[2]");
        assertThat(texte(409, POST, CAISSE, secretaire, recu(un, 3, bakary, 5000, hier))).contains("existe déjà");
    }

    @Test
    void unRecuQuiDepasseLeResteAttendUneDecision() throws Exception {
        String secretaire = compte("SECRETARIAT", "Kadia", "Touré"), appareil = id();
        poste(appareil, secretaire);
        LocalDateTime maintenant = LocalDateTime.now().withNano(0);
        JsonNode premier = corps(200, POST, CAISSE, secretaire, recu(appareil, 1, awa, 60000, maintenant));
        assertThat(premier.get("statut").asText()).isEqualTo("A_VERIFIER");
        assertThat(premier.get("motif").asText()).contains("dépasse");
        assertThat(messages(direction)).anyMatch(m -> m.contains("A-0001"));
        assertThat(corps(200, GET, CAISSE, secretaire, null).get("aVerifier")).hasSize(1);

        String adresse = CAISSE + "/" + premier.get("id").asText();
        assertThat(corps(200, POST, adresse + "/reprendre", secretaire, Map.of("montant", 70000)).get("motif").asText()).contains("au plus");
        JsonNode repris = corps(200, POST, adresse + "/reprendre", secretaire, Map.of("montant", 50000));
        assertThat(repris.get("statut").asText()).isEqualTo("ENREGISTRE");
        assertThat(repris.get("motif").asText()).contains("à rendre");

        JsonNode second = corps(200, POST, CAISSE, secretaire, recu(appareil, 2, awa, 1000, maintenant));
        String autre = CAISSE + "/" + second.get("id").asText() + "/annuler";
        appel(403, POST, autre, secretaire, Map.of("motif", "Rendu"));
        assertThat(corps(200, POST, autre, direction, Map.of("motif", "Argent rendu")).get("statut").asText()).isEqualTo("ANNULE");
        assertThat(corps(200, GET, CAISSE, direction, null).get("aVerifier")).isEmpty();
    }

    @Test
    void lEcolePeutFermerLaCaisseSansInternet() throws Exception {
        jdbc.update("INSERT INTO reglage_frais (etablissement_id, caisse_sans_internet) VALUES (?::uuid, FALSE)", ecole);
        JsonNode pret = poste(id(), direction);
        assertThat(pret.get("ouverte").asBoolean()).isFalse();
        assertThat(pret.get("eleves")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM poste_caisse WHERE etablissement_id = ?::uuid", Integer.class, ecole)).isZero();
    }

    // --- Inscriptions ---

    private Map<String, Object> fiche(String nom, String prenom) {
        Map<String, Object> f = new HashMap<>(Map.of("nom", nom, "prenom", prenom, "dateNaissance", "2013-01-05", "sexe", "F", "niveauId", niveau, "tuteurNom", nom, "tuteurPrenom", "Fatou",
                "tuteurLien", "Mère", "tuteurTelephone", "76 11 22 33", "tuteurLangue", "Bambara"));
        f.put("accordDonnees", true);
        return new HashMap<>(Map.of("id", id(), "saisiLe", LocalDateTime.now().minusDays(2).withNano(0).toString(), "classeId", classe, "fiche", f));
    }

    @Test
    void uneInscriptionArriveUneFoisEtUnDoublonAttendUnChoix() throws Exception {
        String secretaire = compte("SECRETARIAT", "Kadia", "Touré");
        assertThat(corps(200, GET, FICHES, secretaire, null).get("classes")).hasSize(1);
        Map<String, Object> envoi = fiche("Sangaré", "Mariam");
        JsonNode fait = corps(200, POST, FICHES, secretaire, envoi);
        assertThat(corps(200, POST, FICHES, secretaire, envoi).get("inscriptionId")).isEqualTo(fait.get("inscriptionId"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM eleve WHERE etablissement_id = ?::uuid AND nom = 'Sangaré'", Integer.class, ecole)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT statut FROM inscription WHERE id = ?::uuid", String.class, fait.get("inscriptionId").asText())).isEqualTo("EN_ATTENTE");

        // La même élève saisie sur deux appareils.
        Map<String, Object> double_ = fiche("Sangaré", "Mariam");
        JsonNode reponse = corps(200, POST, FICHES, secretaire, double_);
        assertThat(reponse.get("inscriptionId").isNull()).isTrue();
        assertThat(reponse.get("doublons").get(0).get("id")).isEqualTo(fait.get("eleveId"));
        double_.put("eleveId", fait.get("eleveId").asText());
        assertThat(texte(409, POST, FICHES, secretaire, double_)).contains("déjà une inscription");
        double_.remove("eleveId");
        double_.put("nouveau", true);
        assertThat(corps(200, POST, FICHES, secretaire, double_).get("eleveId")).isNotEqualTo(fait.get("eleveId"));
        appel(403, POST, FICHES, loginDe(enseignant("Oumar", "Sow")), envoi);
    }

    @Test
    void unRecuDonneAvantLArriveeDeLInscriptionLaRetrouve() throws Exception {
        String secretaire = compte("SECRETARIAT", "Kadia", "Touré"), appareil = id();
        poste(appareil, secretaire);
        Map<String, Object> envoi = fiche("Sangaré", "Mariam"), recu = recu(appareil, 1, awa, 10000, LocalDateTime.now().withNano(0));
        recu.remove("eleveId");
        recu.put("inscriptionAttendue", envoi.get("id"));
        assertThat(corps(200, POST, CAISSE, secretaire, recu).get("motif").asText()).contains("pas encore enregistrée");
        String eleve = corps(200, POST, FICHES, secretaire, envoi).get("eleveId").asText();
        assertThat(corps(200, POST, CAISSE, secretaire, recu).get("statut").asText()).isEqualTo("ENREGISTRE");
        assertThat(jdbc.queryForObject("SELECT montant FROM paiement_scolarite WHERE eleve_id = ?::uuid AND inscription_en_attente", Integer.class, eleve)).isEqualTo(10000);
    }
}
