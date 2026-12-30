package com.gestionscolaire.donnees;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** DCP-02, 04, 06 et 09. */
class DonneesEcoleTest extends EcoleNeuveTest {

    private static final String D = "/api/donnees-ecole";
    private static final LocalDate JOUR = LocalDate.now();

    @Autowired private ConservationDonnees conservation;
    @Autowired private DemandesDonnees demandes;
    @Autowired private StorageService fichiers;

    private String classe, awa, famille;

    @BeforeEach
    void uneFamille() {
        classe = classe("7e A", 45);
        awa = eleve(classe, "Cissé", "Aïcha", "F");
        famille = parent(awa);
    }

    private void nuit(Runnable tache) {
        TenantContext.set(UUID.fromString(ecole));
        try {
            tache.run();
        } finally {
            TenantContext.clear();
        }
    }

    private long compter(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE etablissement_id = ?::uuid", Long.class, ecole);
    }

    @Test
    void uneFamilleDemandeEtLaDirectionRepond() throws Exception {
        String mien = "/api/espace-eleve/donnees/" + awa;
        corps(201, POST, mien, famille, Map.of("type", "ACCES"));
        assertThat(texte(409, POST, mien, famille, Map.of("type", "ACCES"))).contains("déjà demandé");
        assertThat(texte(409, POST, mien, famille, Map.of("type", "CORRECTION", "message", " "))).contains("quelle donnée");
        corps(201, POST, mien, famille, Map.of("type", "CORRECTION", "message", "Née en 2012"));
        assertThat(messages(direction)).anyMatch(m -> m.startsWith("Demande sur les données"));

        JsonNode attente = corps(200, GET, D + "/demandes", direction, null).get("attente");
        assertThat(attente.findValuesAsText("type")).containsExactly("ACCES", "CORRECTION");
        String acces = attente.get(0).get("id").asText(), correction = attente.get(1).get("id").asText(), zip = mien + "/" + acces + "/dossier";
        texte(409, GET, zip, famille, null);
        texte(400, POST, D + "/demandes/" + correction + "/reponse", direction, Map.of("accepte", false, "reponse", ""));
        texte(204, POST, D + "/demandes/" + correction + "/reponse", direction, Map.of("accepte", false, "reponse", "L'acte de naissance dit 2013."));
        texte(409, POST, D + "/demandes/" + correction + "/reponse", direction, Map.of("accepte", true, "reponse", "Oui"));
        texte(204, POST, D + "/demandes/" + acces + "/reponse", direction, Map.of("accepte", true, "reponse", "Voici le dossier."));
        assertThat(messages(famille)).anyMatch(m -> m.contains("refusé votre demande : corriger")).anyMatch(m -> m.contains("accepté votre demande : voir"));

        JsonNode siennes = corps(200, GET, mien, famille, null);
        assertThat(siennes.get(1).get("dossier").asBoolean()).isTrue();
        assertThat(siennes.get(0).get("reponse").asText()).contains("2013");
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(appel(200, GET, zip, famille, null).getContentAsByteArray()))) {
            assertThat(z.getNextEntry().getName()).isEqualTo("fiche-et-parcours.pdf");
        }
        // L'autre parent n'en voit rien ; une autre famille n'entre pas.
        String autre = parent(awa), etranger = parent(eleve(classe, "Keïta", "Ali", "M"));
        assertThat(corps(200, GET, mien, autre, null)).isEmpty();
        texte(404, GET, zip, autre, null);
        texte(403, GET, mien, etranger, null);
        jdbc.update("UPDATE demande_donnees SET traitee_le = now() - interval '31 days' WHERE id = ?::uuid", acces);
        texte(409, GET, zip, famille, null);
    }

    @Test
    void uneDemandeSurPapierSuitLeMemeCheminEtUneAttenteLongueSeRappelle() throws Exception {
        corps(201, POST, D + "/demandes", direction, Map.of("eleveId", awa, "demandeur", "Fanta Traoré", "type", "OPPOSITION", "message", "Pas de photo sur le site"));
        assertThat(corps(200, GET, D + "/demandes", direction, null).get("attente").get(0).get("papier").asBoolean()).isTrue();
        nuit(demandes::rappeler);
        assertThat(messages(direction)).noneMatch(m -> m.startsWith("Demandes sans réponse"));
        jdbc.update("UPDATE demande_donnees SET recue_le = now() - interval '8 days' WHERE etablissement_id = ?::uuid", ecole);
        nuit(demandes::rappeler);
        assertThat(messages(direction)).anyMatch(m -> m.startsWith("Demandes sans réponse : Une famille attend"));
    }

    @Test
    void leRegistreDesIncidentsNeSeRefaitPas() throws Exception {
        texte(400, POST, D + "/incidents", direction, Map.of("detecteLe", JOUR.plusDays(1).toString(), "description", "Un téléphone perdu"));
        String id = corps(201, POST, D + "/incidents", direction, Map.of("detecteLe", JOUR.minusDays(2).toString(), "description", "Un téléphone perdu")).asText();
        assertThat(texte(409, PUT, D + "/incidents/" + id, direction, Map.of("detecteLe", JOUR.minusDays(2).toString(), "description", "Un téléphone perdu", "closLe", JOUR.toString()))).contains("ce qui a été fait");
        assertThat(texte(409, PUT, D + "/incidents/" + id, direction, Map.of("detecteLe", JOUR.minusDays(2).toString(), "description", "Un téléphone perdu", "autoriteLe", JOUR.minusDays(5).toString()))).contains("avant la découverte");
        Map<String, Object> clos = Map.of("detecteLe", JOUR.minusDays(2).toString(), "description", "Un téléphone perdu", "mesures", "Compte fermé", "famillesLe", JOUR.toString(), "closLe", JOUR.toString());
        texte(204, PUT, D + "/incidents/" + id, direction, clos);
        assertThat(texte(409, PUT, D + "/incidents/" + id, direction, clos)).contains("clos");
        assertThat(corps(200, GET, D + "/incidents", direction, null).get(0).get("mesures").asText()).isEqualTo("Compte fermé");
    }

    @Test
    void rienNeSEffaceSansLeChoixDeLEcole() throws Exception {
        annee("2023-2024", JOUR.minusMonths(30), JOUR.minusMonths(20), "ARCHIVEE");
        String document = fichiers.sauvegarder("justificatifs", id() + ".pdf", new byte[]{1}), recent = fichiers.sauvegarder("justificatifs", id() + ".pdf", new byte[]{1});
        absence(JOUR.minusMonths(22), document);
        absence(JOUR.minusMonths(22), document);
        // Vieille de plus d'un an si l'année avait fini ; elle court encore.
        absence(debutAnnee, recent);
        jdbc.update("UPDATE annee_scolaire SET date_debut = ? WHERE id = ?::uuid", JOUR.minusMonths(14), annee);
        jdbc.update("UPDATE absence SET date = ? WHERE document_justificatif = ?", JOUR.minusMonths(13), recent);

        String photo = fichiers.sauvegarder("photos", awa + ".jpg", new byte[]{1});
        jdbc.update("UPDATE eleve SET photo = ?, statut_scolarite = 'SORTI' WHERE id = ?::uuid", photo, awa);
        jdbc.update("INSERT INTO sante_eleve (eleve_id, informations_urgence, modifie_le, etablissement_id) VALUES (?::uuid, 'x', now(), ?::uuid)", awa, ecole);
        jdbc.update("INSERT INTO sortie_eleve (id, eleve_id, motif, date_sortie, etablissement_id) VALUES (gen_random_uuid(), ?::uuid, 'TRANSFERT', ?, ?::uuid)", awa, JOUR.minusMonths(13), ecole);
        jdbc.update("INSERT INTO pointage_entree (eleve_id, jour, heure, etablissement_id) VALUES (?::uuid, ?, '07:50', ?::uuid)", awa, JOUR.minusMonths(13), ecole);

        nuit(conservation::effacer);
        assertThat(documents()).isEqualTo(3);
        assertThat(compter("sante_eleve") + compter("pointage_entree")).isEqualTo(2);

        texte(400, PUT, D + "/durees/JUSTIFICATIFS", direction, Map.of("mois", 1));
        assertThat(corps(200, GET, D + "/durees/JUSTIFICATIFS?mois=12", direction, null).asInt()).isEqualTo(2);
        assertThat(corps(200, GET, D + "/durees/ANCIENS_ELEVES?mois=24", direction, null).asInt()).isZero();
        for (String type : List.of("JUSTIFICATIFS", "ANCIENS_ELEVES", "POINTAGES", "MESSAGES")) {
            texte(204, PUT, D + "/durees/" + type, direction, Map.of("mois", 12));
        }
        assertThat(corps(200, GET, D + "/durees", direction, null).findValuesAsText("aEffacer")).containsExactly("0", "2", "0", "1", "1");
        nuit(conservation::effacer);
        assertThat(documents()).isEqualTo(1);
        assertThat(compter("absence")).isEqualTo(3);
        assertThat(compter("sante_eleve") + compter("pointage_entree")).isZero();
        assertThat(jdbc.queryForObject("SELECT photo FROM eleve WHERE id = ?::uuid", String.class, awa)).isNull();
        assertThat(Files.exists(fichiers.resoudre(document))).isFalse();
        assertThat(Files.exists(fichiers.resoudre(photo))).isFalse();
        assertThat(Files.exists(fichiers.resoudre(recent))).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM journal_audit WHERE id_entite = ?::uuid AND action = 'DONNEES_EFFACEES'", Long.class, ecole)).isEqualTo(3);

        // Une école peut aussi tout garder, même les préinscriptions.
        jdbc.update("DELETE FROM duree_conservation WHERE etablissement_id = ?::uuid", ecole);
        assertThat(corps(200, GET, D + "/durees", direction, null).get(0).get("mois").asInt()).isEqualTo(6);
        texte(204, PUT, D + "/durees/PREINSCRIPTIONS", direction, Map.of());
        assertThat(corps(200, GET, D + "/durees", direction, null).get(0).get("mois").isNull()).isTrue();
    }

    @Test
    void chacunLitLaPageDeSonEcoleSansCompte() throws Exception {
        jdbc.update("UPDATE etablissement SET telephone = '20 22 00 00' WHERE id = ?::uuid", ecole);
        String page = "/api/public/donnees-ecole/" + ecole;
        assertThat(corps(200, GET, page, null, null).get("contact").asText()).isEqualTo("20 22 00 00");
        texte(204, PUT, D + "/information", direction, Map.of("responsable", "Awa Sidibé", "contact", "donnees@ecole.ml"));
        texte(204, PUT, D + "/durees/MESSAGES", direction, Map.of("mois", 24));
        JsonNode p = corps(200, GET, page, null, null);
        assertThat(p.get("contact").asText()).isEqualTo("donnees@ecole.ml");
        assertThat(json.convertValue(p.get("durees"), Map.class)).isEqualTo(Map.of("PREINSCRIPTIONS", 6, "MESSAGES", 24));
        texte(404, GET, "/api/public/donnees-ecole/" + id(), null, null);
    }

    @Test
    void leResteEstALaDirectionSeule() throws Exception {
        for (String autre : List.of(compte("SECRETARIAT", "Mariam", "Ba"), compte("SURVEILLANCE", "Fatou", "Koné"), loginDe(enseignant("Moussa", "Diarra")), famille)) {
            for (String page : List.of("/demandes", "/incidents", "/durees", "/information")) {
                texte(403, GET, D + page, autre, null);
            }
        }
    }

    private long documents() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM absence WHERE etablissement_id = ?::uuid AND document_justificatif IS NOT NULL", Long.class, ecole);
    }

    private void absence(LocalDate jour, String document) {
        jdbc.update("INSERT INTO absence (id, eleve_id, date, type, statut_justification, date_saisie, saisi_par_utilisateur_id, document_justificatif, nom_fichier_justificatif, etablissement_id) "
                + "SELECT gen_random_uuid(), ?::uuid, ?, 'ABSENCE', 'JUSTIFIE', now(), id, ?, 'mot.pdf', ?::uuid FROM utilisateur WHERE login = ?", awa, jour, document, ecole, direction);
    }
}
