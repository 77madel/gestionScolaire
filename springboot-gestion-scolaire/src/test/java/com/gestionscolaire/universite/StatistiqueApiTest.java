package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tableaux de bord et états statistiques (EF-PIL-01 à 08). */
@Tag("universite")
class StatistiqueApiTest extends PlanningTestBase {

    private static final String STATISTIQUES = API + "/statistiques";

    @AfterEach
    void retirer() {
        for (String table : new String[]{"univ_modele_etat", "univ_versement", "univ_caisse", "univ_remise"}) {
            jdbc.update("DELETE FROM " + table + " WHERE etablissement_id = ?", UNIVERSITE);
        }
    }

    // --- Effectifs (EF-PIL-01) ---

    @Test
    void lesEffectifsSontLesInscriptionsValidees() throws Exception {
        UUID deux = etudiant("P-0002", "Traoré", "Issa", null);
        jdbc.update("UPDATE eleve SET sexe = 'M' WHERE matricule = 'P-0002'");
        jdbc.update("UPDATE univ_inscription SET statut = 'EN_ATTENTE' WHERE id = ?", etudiant("P-0003", "Sow", "Fanta", null));
        assertThat(lireCorps(appeler(scolarite, put(API + "/inscriptions/" + inscriptionAwa + "/nationalite"), Map.of("nationalite", " MALIENNE ")).andExpect(status().isOk()))
                .get("nationalite").asText()).isEqualTo("Malienne");
        UUID ancienne = anneePrecedente();
        inscrire(ancienne, eleve(inscriptionAwa), "ADMISSION");

        JsonNode s = domaine(responsable, "EFFECTIFS", "");
        assertThat(s.at("/chiffres/0/valeur").asInt()).isEqualTo(2);
        assertThat(s.at("/chiffres/0/precedent").asInt()).isEqualTo(1);
        assertThat(rang(tableau(s, "Par formation"), "Licence LINFO")).containsExactly("Licence LINFO", "1", "1", "1", "2", "1", "1");
        assertThat(rang(tableau(s, "Par nationalité"), "Malienne")).containsExactly("Malienne", "1", "50.0", "1", "0");
        assertThat(rang(tableau(s, "Par nationalité"), "Non renseigné")).startsWith("Non renseigné", "1");
        assertThat(rang(tableau(s, "Par faculté"), "Sciences et techniques")).contains("2");

        appeler(scolarite, put(API + "/inscriptions/" + deux + "/nationalite"), Map.of("nationalite", "")).andExpect(status().isOk());
        appeler(responsable, put(API + "/inscriptions/" + deux + "/nationalite"), Map.of("nationalite", "Malienne")).andExpect(status().isForbidden());
    }

    // --- Admissions (EF-PIL-02) ---

    @Test
    void lesAdmissionsSeComparentALAnneePrecedente() throws Exception {
        campagne(annee, 40, "ADMISE", "ADMISE", "REFUSEE", "BROUILLON");
        jdbc.update("UPDATE univ_inscription SET candidature_id = (SELECT id FROM univ_candidature WHERE statut = 'ADMISE' LIMIT 1) WHERE id = ?", inscriptionAwa);
        campagne(anneePrecedente(), 30, "ADMISE");
        JsonNode s = domaine(scolarite, "ADMISSIONS", "");
        assertThat(rang(tableau(s, "Admissions"), "Licence LINFO")).containsExactly("Licence LINFO", "1", "40", "3", "2", "1", "2.5", "1", "0", "1");
        assertThat(rang(tableau(s, "Inscriptions"), "Validées")).containsExactly("Validées", "1", "0", "1");
    }

    // --- Réussite, redoublement, abandon (EF-PIL-03) ---

    @Test
    void laDerniereDecisionSigneeCompte() throws Exception {
        UUID deux = etudiant("P-0002", "Traoré", "Issa", null);
        UUID trois = etudiant("P-0003", "Sow", "Fanta", null);
        UUID quatre = etudiant("P-0004", "Bah", "Ali", null);
        UUID premiere = jury(1, 1, "SIGNE");
        decision(premiere, inscriptionAwa, "VALIDE");
        decision(premiere, deux, "RATTRAPAGE");
        decision(premiere, trois, "RATTRAPAGE");
        decision(premiere, quatre, "AJOURNE");
        UUID rattrapage = jury(1, 2, "SIGNE");
        decision(rattrapage, deux, "VALIDE");
        decision(jury(2, 1, "OUVERT"), inscriptionAwa, "VALIDE");
        jdbc.update("UPDATE univ_inscription SET type = 'REDOUBLEMENT' WHERE id = ?", deux);
        jdbc.update("INSERT INTO univ_depart (etablissement_id, eleve_id, type, motif, date_effet, decision, saisi_le, compte_ferme) VALUES (?, ?, 'SORTIE', 'ABANDON', ?, 'Courrier', now(), false)",
                UNIVERSITE, eleve(quatre), JOUR);

        JsonNode s = domaine(responsable, "REUSSITE", "");
        JsonNode jurys = tableau(s, "Résultats");
        assertThat(jurys.get("lignes")).hasSize(1);
        // 2 validés sur 3 jugés : Fanta attend encore le rattrapage.
        assertThat(rang(jurys, "Licence LINFO")).containsExactly("Licence LINFO", "1", "3", "2", "0", "1", "0", "1", "66.7", "null");
        assertThat(rang(tableau(s, "Redoublement"), "Licence LINFO")).containsExactly("Licence LINFO", "4", "1", "25.0", "null", "1", "25.0", "null");
        assertThat(s.get("chiffres")).allMatch(c -> !c.get("definition").asText().isBlank());
    }

    // --- Finances (EF-PIL-04) ---

    @Test
    void lesFinancesSeRapprochentDesCaisses() throws Exception {
        ouvrirCaisse(scolarite, 0);
        verser(inscriptionAwa, 30000, "ESPECES", null);
        verser(inscriptionAwa, 5000, "VIREMENT", "VIR-1");
        jdbc.update("UPDATE univ_versement SET caisse_id = NULL WHERE mode = 'VIREMENT'");
        UUID deux = etudiant("P-0002", "Traoré", "Issa", null);
        verser(deux, 20000, "ESPECES", null);
        jdbc.update("UPDATE univ_inscription SET statut = 'ANNULEE' WHERE id = ?", deux);

        JsonNode s = domaine(scolarite, "FINANCES", "");
        assertThat(rang(tableau(s, "Situation"), "Licence LINFO")).containsExactly("Licence LINFO", "50000", "0", "50000", "35000", "15000", "0", "70.0");
        assertThat(rang(tableau(s, "Recettes par moyen"), "Espèces")).containsExactly("Espèces", "50000", "0", "50000");
        JsonNode r = tableau(s, "Rapprochement");
        assertThat(rang(r, "Entré dans les caisses")).endsWith("50000");
        assertThat(rang(r, "Versé sur des inscriptions annulées, à retirer")).endsWith("-20000");
        assertThat(rang(r, "Total versé sur les comptes des étudiants")).endsWith("35000");
        assertThat(rang(r, "Différence entre les deux totaux")).endsWith("0");

        for (String domaine : List.of("FINANCES", "finances", "Finances")) {
            assertThat(appeler(responsable, get(STATISTIQUES + "/domaines/" + domaine + "?annee=" + annee), null).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);
        }
        appeler(responsable, get(STATISTIQUES + "/domaines/FINANCES/export?annee=" + annee), null).andExpect(status().isForbidden());
    }

    // --- Heures (EF-PIL-05) et salles (EF-PIL-06) ---

    @Test
    void lesHeuresEtLesSallesSuiventLesSeances() throws Exception {
        seance(keita, grande, PASSE, 8, 10);
        seance(keita, grande, PASSE, 17, 19);
        JsonNode heures = tableau(domaine(direction, "HEURES", ""), "Par enseignant");
        assertThat(rang(heures, "Oumar Keita")).containsExactly("Oumar Keita", "20.0", "4.0", "20.0", "0.0", "0.0", "0.0");
        assertThat(heures.at("/lignes").toString()).contains("/universite/vacations/enseignants/" + keita);
        assertThat(tableau(domaine(responsable, "HEURES", ""), "Par enseignant").get("colonnes").toString()).doesNotContain("Payées");

        appeler(direction, put(STATISTIQUES + "/reglage"), Map.of("ouverture", "08:00", "fermeture", "18:00", "creneau", 120, "jours", List.of(1, 2))).andExpect(status().isOk());
        JsonNode s = domaine(responsable, "SALLES", "&du=" + PASSE + "&au=" + PASSE.plusDays(6));
        // Lundi de 8 h à 10 h, une des deux salles est prise.
        assertThat(rang(tableau(s, "Taux"), "08:00 à 10:00")).containsExactly("08:00 à 10:00", "50.0", "0.0", "25.0");
        // De 17 h à 19 h, seule la première heure est dans l'ouverture : 1 h sur 2 salles pendant 2 h.
        assertThat(rang(tableau(s, "Taux"), "16:00 à 18:00")).containsExactly("16:00 à 18:00", "25.0", "0.0", "12.5");
        assertThat(rang(tableau(s, "Par salle"), "Amphi")).containsExactly("Amphi", "200", "3.0", "20.0", "15.0");
        assertThat(s.at("/chiffres/3/valeur").asDouble()).isEqualTo(1);

        appeler(responsable, put(STATISTIQUES + "/reglage"), Map.of("ouverture", "08:00", "fermeture", "18:00", "creneau", 120, "jours", List.of(1))).andExpect(status().isForbidden());
        appeler(direction, put(STATISTIQUES + "/reglage"), Map.of("ouverture", "18:00", "fermeture", "08:00", "creneau", 120, "jours", List.of(1))).andExpect(status().isConflict());
        appeler(responsable, get(STATISTIQUES + "/domaines/SALLES?annee=" + annee + "&du=" + JOUR.plusDays(1) + "&au=" + JOUR), null).andExpect(status().isConflict());
    }

    // --- États de la tutelle (EF-PIL-08) et exports (EF-PIL-07) ---

    @Test
    void lUniversiteComposeLesEtatsDeLaTutelle() throws Exception {
        etudiant("P-0002", "Traoré", "Issa", null);
        jdbc.update("UPDATE eleve SET sexe = 'M' WHERE matricule = 'P-0002'");
        Map<String, Object> modele = new HashMap<>(Map.of("titre", "Effectifs pour le ministère", "entete", "Ministère de l'enseignement supérieur\nRentrée", "lignes", "FORMATION",
                "sousLignes", "ANNEE_ETUDES", "colonnes", "SEXE"));
        appeler(responsable, post(STATISTIQUES + "/etats"), modele).andExpect(status().isForbidden());
        String id = creer(scolarite, "/statistiques/etats", modele).get("id").asText();
        modele.put("colonnes", "NATIONALITE");
        appeler(scolarite, put(STATISTIQUES + "/etats/" + id), modele).andExpect(status().isConflict());
        modele.put("colonnes", "FORMATION");
        appeler(scolarite, put(STATISTIQUES + "/etats/" + id), modele).andExpect(status().isConflict());

        JsonNode e = lire(responsable, get(STATISTIQUES + "/etats/" + id + "?annee=" + annee));
        assertThat(e.at("/tableaux/0/colonnes").findValuesAsText("titre")).containsExactly("Formation", "Année d'études", "Femmes", "Hommes", "Total");
        assertThat(rang(e.at("/tableaux/0"), "Licence LINFO")).containsExactly("Licence LINFO", "Année 1", "1", "1", "2");

        try (PDDocument pdf = PDDocument.load(fichier(STATISTIQUES + "/etats/" + id + "/export?annee=" + annee))) {
            assertThat(new PDFTextStripper().getText(pdf)).contains("Ministère de l'enseignement supérieur", "Effectifs pour le ministère", "Licence LINFO");
        }
        try (XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(fichier(STATISTIQUES + "/etats/" + id + "/export?classeur=true&annee=" + annee)))) {
            var feuille = classeur.getSheetAt(0);
            assertThat(feuille.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Ministère de l'enseignement supérieur");
            assertThat(feuille.getRow(feuille.getLastRowNum()).getCell(4).getNumericCellValue()).isEqualTo(2);
        }
        appeler(scolarite, delete(STATISTIQUES + "/etats/" + id), null).andExpect(status().isNoContent());
        assertThat(lire(responsable, get(STATISTIQUES + "/etats"))).isEmpty();
    }

    @Test
    void chaqueTableauDeBordSExporte() throws Exception {
        for (String domaine : List.of("EFFECTIFS", "ADMISSIONS", "REUSSITE", "FINANCES", "HEURES", "SALLES")) {
            String url = STATISTIQUES + "/domaines/" + domaine + "/export?annee=" + annee;
            try (PDDocument pdf = PDDocument.load(fichier(url)); XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(fichier(url + "&classeur=true")))) {
                assertThat(pdf.getNumberOfPages()).isPositive();
                assertThat(classeur.getSheetName(0)).isEqualTo("Chiffres");
                assertThat(classeur.getNumberOfSheets()).isGreaterThan(1);
            }
        }
        appeler(jetonDe("awa.planning"), get(STATISTIQUES + "/domaines/EFFECTIFS?annee=" + annee), null).andExpect(status().isForbidden());
        appeler(jetonDe("keita.planning"), get(STATISTIQUES + "/domaines/EFFECTIFS?annee=" + annee), null).andExpect(status().isForbidden());
    }

    // --- Aides ---

    private JsonNode domaine(String jeton, String domaine, String suite) throws Exception {
        return lire(jeton, get(STATISTIQUES + "/domaines/" + domaine + "?annee=" + annee + suite));
    }

    private byte[] fichier(String url) throws Exception {
        return appeler(direction, get(url), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private static JsonNode tableau(JsonNode statistique, String titre) {
        for (JsonNode t : statistique.get("tableaux")) {
            if (t.get("titre").asText().startsWith(titre)) {
                return t;
            }
        }
        throw new AssertionError("Tableau absent : " + titre);
    }

    private List<String> rang(JsonNode tableau, String debut) {
        for (JsonNode l : tableau.get("lignes")) {
            if (l.at("/valeurs/0").asText().equals(debut)) {
                List<String> valeurs = new java.util.ArrayList<>();
                l.get("valeurs").forEach(v -> valeurs.add(v.asText()));
                return valeurs;
            }
        }
        throw new AssertionError("Ligne absente : " + debut + " dans " + tableau.get("lignes"));
    }

    private UUID anneePrecedente() throws Exception {
        LocalDate debut = JOUR.minusDays(60).minusYears(1);
        return UUID.fromString(creer(scolarite, "/annees", Map.of("libelle", debut.getYear() + "-" + (debut.getYear() + 1), "dateDebut", debut.toString(),
                "dateFin", debut.plusDays(330).toString())).at("/annee/id").asText());
    }

    private UUID eleve(UUID inscription) {
        return jdbc.queryForObject("SELECT eleve_id FROM univ_inscription WHERE id = ?", UUID.class, inscription);
    }

    private void inscrire(UUID anneeId, UUID eleve, String type) {
        jdbc.update("INSERT INTO univ_inscription (etablissement_id, annee_id, formation_id, maquette_id, eleve_id, niveau, type, statut, date_inscription, montant, minimum) "
                + "VALUES (?, ?, ?, ?, ?, 1, ?, 'VALIDEE', ?, 0, 0)", UNIVERSITE, anneeId, formation, maquette, eleve, type, JOUR.minusYears(1));
    }

    private void campagne(UUID anneeId, int capacite, String... statuts) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_campagne (id, etablissement_id, annee_id, formation_id, niveau, debut, fin, capacite) VALUES (?, ?, ?, ?, 1, ?, ?, ?)",
                id, UNIVERSITE, anneeId, formation, JOUR.minusDays(10), JOUR, capacite);
        for (int i = 0; i < statuts.length; i++) {
            jdbc.update("INSERT INTO univ_candidature (etablissement_id, campagne_id, numero, statut, nom, prenom, creee_le) VALUES (?, ?, ?, ?, 'Ba', 'Ami', now())",
                    UNIVERSITE, id, id.toString().substring(0, 8) + i, statuts[i]);
        }
    }

    private UUID jury(int semestre, int session, String statut) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id, UNIVERSITE, annee, formation, semestre, session, statut, compteKeita);
        return id;
    }

    private void decision(UUID jury, UUID inscription, String decision) {
        jdbc.update("INSERT INTO univ_jury_decision (etablissement_id, jury_id, inscription_id, proposee, decision, decidee_par_id, decidee_le) VALUES (?, ?, ?, ?, ?, ?, now())",
                UNIVERSITE, jury, inscription, decision, decision, compteKeita);
    }

    private void verser(UUID inscription, long montant, String mode, String reference) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("montant", montant, "mode", mode));
        dto.put("reference", reference);
        appeler(scolarite, post(API + "/inscriptions/" + inscription + "/versements"), dto).andExpect(status().is2xxSuccessful());
    }

    private void seance(UUID enseignant, UUID salle, LocalDate jour, int debut, int fin) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_seance (id, etablissement_id, annee_id, serie_id, ec_id, enseignant_id, salle_id, type, debut, fin, statut, occupe, publiee) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, 'CM', ?, ?, 'FAITE', true, true)", id, UNIVERSITE, annee, id, ec, enseignant, salle, jour.atTime(debut, 0), jour.atTime(fin, 0));
        jdbc.update("INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, occupe, debut, fin) SELECT ?, id, ?, true, debut, fin FROM univ_seance WHERE id = ?", UNIVERSITE, cm, id);
    }
}
