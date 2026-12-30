package com.gestionscolaire.passage;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** EXA-05 à EXA-08, automatismes 15 et 21, règles 16.1. */
class PassageEcoleTest extends EcoleNeuveTest {

    @Autowired private CampagnePassage campagne;

    private String periode() {
        String id = id();
        jdbc.update("INSERT INTO periode (id, libelle, annee_scolaire_id, date_debut, date_fin, date_limite_saisie_notes, periode_finale, etablissement_id) VALUES (?::uuid, 'Trimestre 3', ?::uuid, ?, ?, ?, TRUE, ?::uuid)",
                id, annee, LocalDate.now().minusDays(50), LocalDate.now().minusDays(2), LocalDate.now(), ecole);
        return id;
    }

    private void bulletin(String eleve, String classe, String periode, double moyenne) {
        jdbc.update("INSERT INTO bulletin (eleve_id, classe_id, periode_id, moyenne_generale, statut, date_generation, heures_absence, nombre_retards, note_conduite, etablissement_id) VALUES (?::uuid, ?::uuid, ?::uuid, ?, 'PUBLIE', now(), 4, 2, 15, ?::uuid)",
                eleve, classe, periode, moyenne, ecole);
    }

    private void nuit() {
        TenantContext.set(UUID.fromString(ecole));
        campagne.proposer();
        TenantContext.clear();
    }

    private JsonNode ligne(String classe, String eleve) throws Exception {
        for (JsonNode l : corps(200, GET, "/api/decisions-fin-annee/classes/" + classe, direction, null)) {
            if (l.get("eleveId").asText().equals(eleve)) {
                return l;
            }
        }
        throw new AssertionError("Pas de décision pour " + eleve);
    }

    private static Map<String, Object> choix(Object... c) {
        Map<String, Object> m = new HashMap<>(Map.of("demandeFamille", false));
        for (int i = 0; i < c.length; i += 2) {
            m.put((String) c[i], c[i + 1]);
        }
        return m;
    }

    @Test
    void leConseilDecideEtLaRentreeSePrepare() throws Exception {
        String septieme = niveau, huitieme = niveau("8e année", 8), classe = classe("7e A", 40), trimestre = periode();
        String bon = eleve(classe, "Traoré", "Awa", "F"), limite = eleve(classe, "Keïta", "Ali", "M"), faible = eleve(classe, "Sow", "Ina", "F"), dur = eleve(classe, "Diallo", "Bah", "M"), sansNote = eleve(classe, "Zerbo", "Paul", "M");
        bulletin(bon, classe, trimestre, 13);
        bulletin(limite, classe, trimestre, 9.4);
        bulletin(faible, classe, trimestre, 6);
        bulletin(dur, classe, trimestre, 7);
        jdbc.update("UPDATE eleve SET nombre_redoublements = 2 WHERE id = ?::uuid", faible);
        String parent = parent(bon), responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Ali", "Keïta");

        nuit();
        nuit();
        assertThat(messages(responsable)).singleElement().asString().contains("4 nouvelle(s)");
        JsonNode vue = corps(200, GET, "/api/decisions-fin-annee/classes?anneeScolaireId=" + annee, responsable, null).get(0);
        assertThat(List.of(vue.get("eleves").asInt(), vue.get("enAttente").asInt(), vue.get("sansProposition").asInt())).containsExactly(5, 4, 1);
        assertThat(ligne(classe, bon).get("proposition").asText()).isEqualTo("PASSAGE");
        assertThat(ligne(classe, limite).get("proposition").asText()).isEqualTo("CAS_A_EXAMINER");
        assertThat(ligne(classe, faible).get("alerteRedoublements").asBoolean()).isTrue();
        assertThat(ligne(classe, dur).get("proposition").asText()).isEqualTo("REDOUBLEMENT");
        assertThat(ligne(classe, bon).get("retards").asInt()).isEqualTo(2);

        // En lot : le cas à examiner demande un choix.
        JsonNode bilan = corps(200, POST, "/api/decisions-fin-annee/valider-lot", responsable,
                Map.of("demandeFamille", false, "decisions", List.of(ligne(classe, bon).get("id").asText(), ligne(classe, limite).get("id").asText(), ligne(classe, faible).get("id").asText())));
        assertThat(bilan.get("faits").asInt()).isEqualTo(2);
        assertThat(bilan.get("refus").get(0).get("eleve").asText()).isEqualTo("Ali Keïta");

        // Exclusion : la direction seule, avec un motif et la famille entendue.
        String exclu = "/api/decisions-fin-annee/" + ligne(classe, dur).get("id").asText();
        Map<String, Object> exclusion = choix("type", "EXCLUSION", "motif", "Violences répétées", "familleEntendueLe", LocalDate.now().minusDays(1));
        texte(409, POST, exclu + "/valider", responsable, exclusion);
        texte(409, POST, exclu + "/valider", direction, choix("type", "EXCLUSION", "motif", "Violences"));
        texte(200, POST, exclu + "/valider", direction, exclusion);
        assertThat(jdbc.queryForObject("SELECT motif FROM sortie_eleve WHERE eleve_id = ?::uuid", String.class, dur)).isEqualTo("EXCLUSION");
        texte(403, POST, exclu + "/rouvrir", responsable, null);
        appel(204, POST, exclu + "/rouvrir", direction, null);
        assertThat(ligne(classe, dur).get("statut").asText()).isEqualTo("EN_ATTENTE");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sortie_eleve WHERE eleve_id = ?::uuid", Integer.class, dur)).isZero();

        // La nouvelle année : dossiers préparés, puis familles prévenues après accord sur le nombre.
        String prochaine = annee("2027-2028", LocalDate.now().plusDays(240), LocalDate.now().plusDays(500), "ARCHIVEE"), r = "/api/annees-scolaires/" + prochaine + "/rentree";
        texte(403, GET, r, responsable, null);
        texte(409, POST, r + "/preparer", direction, null);
        jdbc.update("INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, '8e A', 40, ?::uuid)", huitieme, prochaine, ecole);
        JsonNode etat = corps(200, GET, r, direction, null);
        assertThat(List.of(etat.get("aPreparer").asInt(), etat.get("decisionsEnAttente").asInt(), etat.get("sansDecision").asInt())).containsExactly(2, 2, 1);
        assertThat(corps(200, GET, "/api/decisions-fin-annee/a-reinscrire?anneeScolaireActiveId=" + prochaine, direction, null)).hasSize(2);
        bilan = corps(200, POST, r + "/preparer", direction, null);
        assertThat(bilan.get("faits").asInt()).isEqualTo(1);
        assertThat(bilan.get("refus").get(0).get("raison").asText()).contains("Aucune classe de 7e");
        assertThat(corps(200, POST, r + "/annoncer", direction, null).get("faite").asBoolean()).isFalse();
        assertThat(messages(parent)).noneMatch(m -> m.startsWith("Réinscription"));
        assertThat(corps(200, POST, r + "/annoncer?confirme=true", direction, null).get("familles").asInt()).isEqualTo(1);
        assertThat(messages(parent)).anyMatch(m -> m.startsWith("Réinscription") && m.contains("8e A"));
        assertThat(corps(200, GET, r, direction, null).get("aAnnoncer").asInt()).isZero();
        texte(409, POST, r + "/annoncer?confirme=true", direction, null);
    }

    @Test
    void enClasseDExamenLeResultatOfficielDecide() throws Exception {
        niveau = niveau("9e année", 9);
        String classe = classe("9e A", 40), admis = eleve(classe, "Traoré", "Awa", "F"), ajourne = eleve(classe, "Sow", "Ina", "F"), parti = eleve(classe, "Ba", "Omar", "M");
        periode();
        String session = corps(201, POST, "/api/examens", direction, Map.of("anneeScolaireId", annee, "type", "DEF", "libelle", "DEF", "classes", List.of(classe))).get("id").asText();
        nuit();
        assertThat(corps(200, GET, "/api/decisions-fin-annee/classes/" + classe, direction, null)).isEmpty();
        for (JsonNode c : corps(200, GET, "/api/examens/" + session + "/candidats", direction, null).get("candidats")) {
            appel(204, PUT, "/api/examens/" + session + "/resultats", direction, Map.of("resultats", List.of(Map.of("candidatId", c.get("id").asText(), "resultat", c.get("eleveId").asText().equals(admis) ? "ADMIS" : "AJOURNE"))));
        }
        nuit();
        JsonNode a = ligne(classe, admis), b = ligne(classe, ajourne);
        assertThat(a.get("type").asText()).isEqualTo("SORTIE");
        assertThat(a.get("motifSortie").asText()).isEqualTo("ORIENTE_LYCEE");
        assertThat(texte(409, POST, "/api/decisions-fin-annee/" + b.get("id").asText() + "/valider", direction, choix("niveauId", niveau))).contains("famille");
        texte(200, POST, "/api/decisions-fin-annee/" + b.get("id").asText() + "/valider", direction, choix("niveauId", niveau, "demandeFamille", true));
        texte(200, POST, "/api/decisions-fin-annee/" + ligne(classe, parti).get("id").asText() + "/valider", direction, choix("type", "SORTIE"));
        texte(200, POST, "/api/decisions-fin-annee/" + a.get("id").asText() + "/valider", direction, choix());
        assertThat(jdbc.queryForObject("SELECT motif FROM sortie_eleve WHERE eleve_id = ?::uuid", String.class, parti)).isEqualTo("NON_ADMIS");

        // Anciens élèves : rien sans accord, tout s'efface si l'accord est retiré.
        String secretaire = compte("SECRETARIAT", "Mariam", "Cissé");
        JsonNode anciens = corps(200, GET, "/api/anciens-eleves?q=traore", secretaire, null).get("content");
        assertThat(anciens).hasSize(1);
        assertThat(anciens.get(0).get("derniereClasse").asText()).isEqualTo("9e A");
        texte(400, PUT, "/api/anciens-eleves/" + admis, secretaire, Map.of("accordPar", "Awa", "situation", "ETUDES"));
        appel(204, PUT, "/api/anciens-eleves/" + admis, secretaire, Map.of("accordPar", "Fanta Traoré", "accordLe", LocalDate.now(), "situation", "ETUDES", "details", "Lycée de Ségou"));
        texte(409, PUT, "/api/anciens-eleves/" + ajourne, secretaire, Map.of("accordPar", "x", "accordLe", LocalDate.now(), "situation", "ETUDES"));
        assertThat(corps(200, GET, "/api/anciens-eleves/situations", secretaire, null).get("suivis").asInt()).isEqualTo(1);
        appel(204, DELETE, "/api/anciens-eleves/" + admis, secretaire, null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM suivi_ancien WHERE eleve_id = ?::uuid", Integer.class, admis)).isZero();
    }

    @Test
    void laFamilleEcritSesVoeuxEtLeConseilDonneSonAvis() throws Exception {
        String dixieme = niveau("10e année", 10), onzieme = niveau("11e année", 11), sciences = id(), lettres = id();
        niveau = dixieme;
        String classe = classe("10e A", 40), eleve = eleve(classe, "Traoré", "Awa", "F"), parent = parent(eleve), trimestre = periode();
        for (String[] f : new String[][]{{sciences, "Sciences"}, {lettres, "Lettres"}}) {
            jdbc.update("INSERT INTO filiere (id, libelle, code, etablissement_id) VALUES (?::uuid, ?, ?, ?::uuid)", f[0], f[1], f[0].substring(0, 6), ecole);
            jdbc.update("INSERT INTO classe (id, niveau_id, annee_scolaire_id, nom, effectif_max, filiere_id, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?, 30, ?::uuid, ?::uuid)", onzieme, annee, "11e " + f[1], f[0], ecole);
        }
        bulletin(eleve, classe, trimestre, 13);
        assertThat(corps(200, GET, "/api/espace-eleve/orientation/" + eleve, parent, null)).isEmpty();
        Map<String, Object> voeux = Map.of("voeux", List.of(Map.of("filiereId", sciences), Map.of("filiereId", lettres)));
        texte(409, PUT, "/api/espace-eleve/orientation/" + eleve, parent, voeux);
        texte(200, PUT, "/api/decisions-fin-annee/reglages", direction, Map.of("seuilPassage", 10, "seuilConseil", 9, "redoublementsMax", 2, "voeuxMax", 2, "voeuxJusquAu", LocalDate.now().plusDays(5)));
        appel(204, PUT, "/api/espace-eleve/orientation/" + eleve, parent, voeux);
        texte(409, PUT, "/api/espace-eleve/orientation/" + eleve, parent, Map.of("voeux", List.of(Map.of("filiereId", sciences), Map.of("filiereId", sciences))));

        assertThat(corps(200, GET, "/api/orientation/classes?anneeScolaireId=" + annee, direction, null)).hasSize(1);
        JsonNode o = corps(200, GET, "/api/orientation/classes/" + classe, direction, null);
        assertThat(o.get("filieres")).hasSize(2);
        assertThat(o.get("filieres").get(1).get("premiersVoeux").asInt()).isEqualTo(1);
        assertThat(o.get("eleves").get(0).get("voeux")).hasSize(2);
        appel(204, PUT, "/api/orientation/inscriptions/" + o.get("eleves").get(0).get("inscriptionId").asText(), direction, Map.of("voeux", List.of(Map.of("filiereId", sciences, "avis", "FAVORABLE"))));
        // L'avis reste entre membres du conseil tant que les vœux sont ouverts.
        assertThat(corps(200, GET, "/api/espace-eleve/orientation/" + eleve, parent, null).get(0).get("voeux").get(0).get("avis").isNull()).isTrue();

        nuit();
        JsonNode d = ligne(classe, eleve);
        assertThat(d.get("voeux").get(0).asText()).isEqualTo("Sciences");
        assertThat(corps(200, POST, "/api/decisions-fin-annee/valider-lot", direction, Map.of("demandeFamille", false, "decisions", List.of(d.get("id").asText()))).get("faits").asInt()).isEqualTo(1);
        assertThat(ligne(classe, eleve).get("filiere").asText()).isEqualTo("Sciences");
        assertThat(corps(200, GET, "/api/orientation/classes/" + classe, direction, null).get("filieres").get(1).get("valides").asInt()).isEqualTo(1);
        texte(403, GET, "/api/orientation/classes/" + classe, parent, null);
    }
}
