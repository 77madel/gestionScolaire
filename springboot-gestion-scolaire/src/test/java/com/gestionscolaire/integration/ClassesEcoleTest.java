package com.gestionscolaire.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.classes.EffectifsService;
import com.gestionscolaire.edt.PropositionEdtService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Vie des classes : effectifs, changements, répartition, affectations groupées et copie d'une année (cahier V2, CLS-01 à CLS-10). */
class ClassesEcoleTest extends EcoleNeuveTest {

    @Autowired private EffectifsService effectifs;
    @Autowired private PropositionEdtService propositions;

    @Test
    void unEleveChangeDeClasseEtLePassageResteEcrit() throws Exception {
        String a = classe("7e A", 45), b = classe("7e B", 1), eleve = eleve(a, "Traoré", "Ali", "M"), famille = parent(eleve), responsable = compte("RESPONSABLE_PEDAGOGIQUE", "Oumar", "Sow");
        String adresse = "/api/inscriptions/" + inscription(eleve) + "/transferer";
        texte(400, POST, adresse, responsable, Map.of("classeId", b, "motif", " ", "depasser", false));
        assertThat(texte(409, POST, adresse, responsable, changement(a, false))).contains("déjà dans cette classe");
        JsonNode histoire = corps(200, POST, adresse, responsable, changement(b, false));
        assertThat(histoire.get(0).get("ancienne").asText()).isEqualTo("7e A");
        assertThat(histoire.get(0).get("decidePar").asText()).isEqualTo("Oumar Sow");
        assertThat(messages(famille)).singleElement().asString().contains("Ali Traoré passe de 7e A en 7e B");

        // 7e B n'a qu'une place : seule la direction peut aller au-delà, et en le demandant.
        String autre = eleve(a, "Keïta", "Awa", "F");
        adresse = "/api/inscriptions/" + inscription(autre) + "/transferer";
        assertThat(texte(409, POST, adresse, direction, changement(b, false))).contains("2 élèves pour 1 places");
        appel(403, POST, adresse, responsable, changement(b, true));
        corps(200, POST, adresse, direction, changement(b, true));
        assertThat(corps(200, GET, "/api/inscriptions/eleve/" + autre + "/changements-classe", direction, null)).hasSize(1);
        appel(403, POST, adresse, compte("SECRETARIAT", "Rokia", "Konaté"), changement(a, false));
    }

    @Test
    void uneClassePleineSeSignaleSeDedoubleEtSeRepartit() throws Exception {
        String a = classe("7e A", 10);
        for (int i = 0; i < 10; i++) {
            eleve(a, "Élève" + i, i % 2 == 0 ? "Awa" : "Ali", i % 2 == 0 ? "F" : "M");
        }
        jdbc.update("UPDATE inscription SET decide_le = now() WHERE classe_id = ?::uuid", a);
        JsonNode e = corps(200, GET, "/api/classes/effectifs?anneeScolaireId=" + annee, direction, null).get(0);
        assertThat(e.get("effectif").asInt()).isEqualTo(10);
        assertThat(e.get("filles").asInt()).isEqualTo(5);
        assertThat(e.get("etat").asText()).isEqualTo("COMPLETE");
        dansLEcole(effectifs::alerter);
        assertThat(messages(direction)).singleElement().asString().contains("Classes presque pleines", "7e A (10 sur 10)");
        jdbc.update("UPDATE inscription SET decide_le = now() - interval '3 days' WHERE classe_id = ?::uuid", a);
        dansLEcole(effectifs::alerter);
        assertThat(messages(direction)).hasSize(1);

        String repartition = "/api/repartition-classes?anneeScolaireId=" + annee + "&niveauId=" + niveau;
        assertThat(texte(409, GET, repartition, direction, null)).contains("au moins deux classes");
        assertThat(texte(409, POST, "/api/classes/" + a + "/dedoubler", direction, Map.of("nom", "7E a", "effectifMax", 10))).contains("porte déjà le nom");
        String b = corps(201, POST, "/api/classes/" + a + "/dedoubler", direction, Map.of("nom", "7e B", "effectifMax", 10)).get("id").asText();
        JsonNode r = corps(200, GET, repartition, direction, null);
        assertThat(r.get("changements").asInt()).isEqualTo(5);
        List<Map<String, Object>> mouvements = new ArrayList<>();
        int filles = 0;
        for (JsonNode x : r.get("eleves")) {
            if (x.get("classeProposee").asText().equals(b)) {
                mouvements.add(Map.of("inscriptionId", x.get("inscriptionId").asText(), "classeId", b));
                filles += x.get("fille").asBoolean() ? 1 : 0;
            }
        }
        assertThat(filles).isBetween(2, 3);
        assertThat(corps(200, POST, "/api/repartition-classes", direction, Map.of("mouvements", mouvements, "depasser", false)).get("changements").asInt()).isEqualTo(5);
        assertThat(corps(200, GET, "/api/classes/effectifs?anneeScolaireId=" + annee, direction, null).findValuesAsText("effectif")).containsExactly("5", "5");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM changement_classe WHERE nouvelle_classe_id = ?::uuid AND motif = 'Répartition des classes'", Long.class, b)).isEqualTo(5);
    }

    @Test
    void laRepartitionConnaitLesFratriesEtResteDansLeNiveau() throws Exception {
        String a = classe("7e A", 45), b = classe("7e B", 45), aine = eleve(a, "Traoré", "Ali", "M"), cadet = eleve(b, "Traoré", "Issa", "M");
        eleve(a, "Diallo", "Awa", "F");
        eleve(b, "Diallo", "Sira", "F");
        parent(aine, cadet);
        JsonNode r = corps(200, GET, "/api/repartition-classes?anneeScolaireId=" + annee + "&niveauId=" + niveau + "&fratries=ENSEMBLE", direction, null);
        List<String> classes = new ArrayList<>();
        r.get("eleves").forEach(x -> {
            if (x.get("nom").asText().equals("Traoré")) {
                assertThat(x.get("fratrie").asInt()).isEqualTo(1);
                classes.add(x.get("classeProposee").asText());
            }
        });
        assertThat(classes.get(0)).isEqualTo(classes.get(1));
        String septieme = niveau;
        niveau = niveau("8e année", 8);
        String huitieme = classe("8e A", 45);
        niveau = septieme;
        assertThat(texte(409, POST, "/api/repartition-classes", direction, Map.of("mouvements", List.of(Map.of("inscriptionId", inscription(aine), "classeId", huitieme)), "depasser", false)))
                .contains("même niveau");
    }

    @Test
    void unMaitrePrendTouteSaClasseEtLesClassesJumeleesComptentUneFois() throws Exception {
        String a = classe("7e A", 45), b = classe("7e B", 45), lecture = matiere("Lecture", 6), calcul = matiere("Calcul", 5), maitre = enseignant("Awa", "Koné"), autre = enseignant("Issa", "Ba");
        affecter(autre, b, calcul, 5);
        jdbc.update("UPDATE enseignant SET volume_horaire_max = 11 WHERE id = ?::uuid", maitre);
        JsonNode r = corps(200, POST, "/api/affectations-enseignants/maitre-unique", direction, Map.of("enseignantId", maitre, "classeIds", List.of(a, b)));
        assertThat(r.get("affectations").asInt()).isEqualTo(3);
        assertThat(r.get("dejaPrises").get(0).asText()).isEqualTo("7e B, Calcul : Issa Ba");
        JsonNode siennes = corps(200, GET, "/api/affectations-enseignants/enseignant/" + maitre + "?anneeScolaireId=" + annee, direction, null);
        List<String> commune = new ArrayList<>();
        siennes.forEach(x -> {
            assertThat(x.get("codeRegroupement").isNull()).isEqualTo(x.get("matiereId").asText().equals(calcul));
            if (x.get("matiereId").asText().equals(lecture)) {
                commune.add(x.get("id").asText());
            }
        });
        assertThat(commune).hasSize(2);
        // Séparées, les deux classes font 17 heures au lieu de 11.
        assertThat(texte(409, POST, "/api/affectations-enseignants/" + commune.get(0) + "/separer", direction, null)).contains("17 h par semaine, au-delà de ses 11 h");
        jdbc.update("UPDATE enseignant SET volume_horaire_max = 20 WHERE id = ?::uuid", maitre);
        appel(204, POST, "/api/affectations-enseignants/" + commune.get(0) + "/separer", direction, null);
        appel(204, POST, "/api/affectations-enseignants/reunir", direction, Map.of("affectationIds", commune));
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT code_regroupement) FROM affectation_enseignant WHERE matiere_id = ?::uuid AND code_regroupement IS NOT NULL", Long.class, lecture)).isEqualTo(1);
    }

    @Test
    void unNouvelEnseignantReprendLesCoursPublies() throws Exception {
        String a = classe("7e A", 45), b = classe("7e B", 45), maths = matiere("Mathématiques", 2), moussa = enseignant("Moussa", "Diarra"), awa = enseignant("Awa", "Koné");
        salle("Salle 1", 45, null);
        salle("Salle 2", 45, null);
        String affectation = affecter(moussa, a, maths, 2);
        dansLEcole(propositions::proposer);
        assertThat(corps(200, GET, "/api/emplois-du-temps?anneeScolaireId=" + annee, direction, null)).isEmpty();
        affecter(moussa, b, maths, 2);
        dansLEcole(propositions::proposer);
        assertThat(messages(direction)).singleElement().asString().contains("un premier emploi du temps est prêt. Vérifiez-le");
        String projet = corps(200, GET, "/api/emplois-du-temps?anneeScolaireId=" + annee, direction, null).get(0).get("id").asText();
        corps(200, POST, "/api/emplois-du-temps/" + projet + "/publier", direction, Map.of("dateEffet", debutAnnee, "accepterManques", false));
        assertThat(texte(409, DELETE, "/api/affectations-enseignants/" + affectation, direction, null)).contains("Changer d'enseignant");

        assertThat(corps(200, POST, "/api/affectations-enseignants/" + affectation + "/remplacer", direction, Map.of("enseignantId", awa)).get("publie").asBoolean()).isTrue();
        assertThat(corps(200, GET, "/api/creneaux-edt/enseignant/" + awa + "?anneeScolaireId=" + annee, direction, null)).hasSize(2);
        assertThat(corps(200, GET, "/api/creneaux-edt/enseignant/" + moussa + "?anneeScolaireId=" + annee, direction, null)).hasSize(2);
        assertThat(corps(200, GET, "/api/emplois-du-temps?anneeScolaireId=" + annee, direction, null).findValuesAsText("enVigueur")).containsExactly("true", "false");
        assertThat(messages(loginDe(awa))).singleElement().asString().contains("Vos cours changent");

        // Celui qui n'est pas libre à ces heures ne publie rien : un projet attend d'être corrigé.
        jdbc.update("INSERT INTO disponibilite_enseignant (id, enseignant_id, annee_scolaire_id, jour, debut, fin, disponible, etablissement_id) "
                + "SELECT gen_random_uuid(), ?::uuid, ?::uuid, j, TIME '00:00', TIME '23:00', false, ?::uuid FROM unnest(ARRAY['LUNDI','MARDI','MERCREDI','JEUDI','VENDREDI']) j", moussa, annee, ecole);
        assertThat(corps(200, POST, "/api/affectations-enseignants/" + affectation + "/remplacer", direction, Map.of("enseignantId", moussa)).get("publie").asBoolean()).isFalse();
        JsonNode versions = corps(200, GET, "/api/emplois-du-temps?anneeScolaireId=" + annee, direction, null);
        assertThat(versions.get(0).get("statut").asText()).isEqualTo("PROJET");
        assertThat(texte(200, GET, "/api/emplois-du-temps/" + versions.get(0).get("id").asText() + "/controle", direction, null)).contains("hors de ses disponibilités");
        assertThat(corps(200, GET, "/api/creneaux-edt/enseignant/" + awa + "?anneeScolaireId=" + annee, direction, null)).hasSize(2);
    }

    @Test
    void uneAnneeRepriseDeLaPrecedente() throws Exception {
        String a = classe("7e A", 45), maths = matiere("Mathématiques", 4), francais = matiere("Français", 4), moussa = enseignant("Moussa", "Diarra"), parti = enseignant("Issa", "Ba");
        classe("7e B", 40);
        jdbc.update("UPDATE classe SET professeur_principal_id = ?::uuid, vacation = 'MATIN' WHERE id = ?::uuid", moussa, a);
        affecter(moussa, a, maths, 4);
        affecter(parti, a, francais, 4);
        jdbc.update("UPDATE enseignant SET statut = 'INACTIF' WHERE id = ?::uuid", parti);
        corps(200, PUT, "/api/tarifs-scolarite", direction, Map.of("niveauId", niveau, "anneeScolaireId", annee, "montantFraisInscription", 5000, "montantScolariteAnnuelle", 30000, "annexes", List.of(),
                "tranches", List.of(Map.of("libelle", "1re tranche", "dateEcheance", debutAnnee.plusDays(10), "montant", 30000))));
        String suivante = annee("2027-2028", debutAnnee.plusYears(1), LocalDate.now().plusDays(200).plusYears(1), "ARCHIVEE");
        assertThat(corps(200, GET, "/api/annees-scolaires/" + annee + "/structure", direction, null).toString()).isEqualTo("{\"classes\":2,\"affectations\":2,\"tarifs\":1,\"disponibilites\":0}");
        Map<String, Object> demande = Map.of("sourceId", annee, "affectations", true, "tarifs", true, "disponibilites", true);
        JsonNode r = corps(200, POST, "/api/annees-scolaires/" + suivante + "/copier-structure", direction, demande);
        assertThat(r.get("copie").toString()).isEqualTo("{\"classes\":2,\"affectations\":1,\"tarifs\":1,\"disponibilites\":0}");
        assertThat(r.get("avertissements").get(0).asText()).contains("Issa Ba");
        assertThat(jdbc.queryForObject("SELECT vacation || professeur_principal_id FROM classe WHERE annee_scolaire_id = ?::uuid AND nom = '7e A'", String.class, suivante)).isEqualTo("MATIN" + moussa);
        assertThat(jdbc.queryForObject("SELECT date_echeance FROM echeance_scolarite WHERE annee_scolaire_id = ?::uuid", LocalDate.class, suivante)).isEqualTo(debutAnnee.plusDays(10).plusYears(1));
        // Refaite, elle n'ajoute rien.
        assertThat(corps(200, POST, "/api/annees-scolaires/" + suivante + "/copier-structure", direction, demande).get("copie").toString()).isEqualTo("{\"classes\":0,\"affectations\":0,\"tarifs\":0,\"disponibilites\":0}");
        appel(403, POST, "/api/annees-scolaires/" + suivante + "/copier-structure", compte("RESPONSABLE_PEDAGOGIQUE", "Oumar", "Sow"), demande);
    }

    // --- Raccourcis ---

    private void dansLEcole(Runnable tache) {
        TenantContext.set(UUID.fromString(ecole));
        try {
            tache.run();
        } finally {
            TenantContext.clear();
        }
    }

    private String inscription(String eleve) {
        return jdbc.queryForObject("SELECT id::text FROM inscription WHERE eleve_id = ?::uuid", String.class, eleve);
    }

    private static Map<String, Object> changement(String classe, boolean depasser) {
        return Map.of("classeId", classe, "motif", "Rapprochement", "depasser", depasser);
    }
}
