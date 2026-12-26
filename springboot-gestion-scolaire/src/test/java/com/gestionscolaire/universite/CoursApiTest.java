package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.service.AnnonceCours;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Supports de cours, cahier de textes et devoirs (EF-CRS-01 à 06). */
class CoursApiTest extends PlanningTestBase {

    private static final String COURS = API + "/cours";
    private static final String MIENS = API + "/mes-cours";
    private static final MockMultipartFile PDF = new MockMultipartFile("fichier", "Chapitre 1.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
    private static final LocalDateTime MAINTENANT = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

    @Autowired
    private AnnonceCours annonce;

    private final UUID compteBah = UUID.randomUUID();
    private String cours;
    private String professeur;
    private String awa;
    private String bah;

    /** Issa Bah est dans la même université, mais dans une autre formation. */
    @BeforeEach
    void ouvrirLesComptes() throws Exception {
        cours = "/" + annee + "/" + ec;
        professeur = jetonDe("keita.planning");
        awa = jetonDe("awa.planning");
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Bah', 'Issa', ?, ?, 'ELEVE', true, now())", compteBah, UNIVERSITE, "bah." + compteBah, MOT_DE_PASSE);
        UUID inscription = etudiant("P-0002", "Bah", "Issa", compteBah);
        UUID autre = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_formation (id, etablissement_id, unite_id, code, intitule, diplome, nombre_semestres) SELECT ?, etablissement_id, unite_id, 'LDROIT', 'Droit', diplome, 6 "
                + "FROM univ_formation WHERE id = ?", autre, formation);
        UUID programme = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_maquette (id, etablissement_id, formation_id, version, promotion, statut) VALUES (?, ?, ?, 1, '2026', 'VALIDEE')", programme, UNIVERSITE, autre);
        ec(programme, "DR1", "Droit civil", null);
        jdbc.update("DELETE FROM univ_groupe_membre WHERE inscription_id = ?", inscription);
        jdbc.update("UPDATE univ_inscription SET formation_id = ?, maquette_id = ? WHERE id = ?", autre, programme, inscription);
        bah = jetonDe("bah." + compteBah);
    }

    @AfterEach
    void retirerBah() {
        TenantContext.clear();
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteBah);
    }

    // --- Documents ---

    @Test
    void seulsLesInscritsAuCoursLisentUnDocument() throws Exception {
        JsonNode s = support(Map.of("titre", "Chapitre 1"), PDF).at("/supports/0");
        assertThat(s.get("cible").asText()).isEqualTo("Tout le cours");
        assertThat(s.get("poids").asInt()).isEqualTo(13);
        String fichier = "/supports/" + s.get("id").asText() + "/fichier";

        assertThat(lire(awa, get(MIENS)).at("/0/supports").asInt()).isEqualTo(1);
        assertThat(lire(awa, get(MIENS + cours)).at("/supports/0/titre").asText()).isEqualTo("Chapitre 1");
        assertThat(appeler(awa, get(MIENS + fichier), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).isEqualTo("%PDF-1.4 test".getBytes());
        assertThat(notifications(compteAwa)).isEqualTo(1);

        assertThat(lire(bah, get(MIENS)).findValuesAsText("intitule")).containsExactly("Droit civil");
        appeler(bah, get(MIENS + cours), null).andExpect(status().isNotFound());
        appeler(bah, get(MIENS + fichier), null).andExpect(status().isNotFound());
        appeler(awa, get(COURS + fichier), null).andExpect(status().isForbidden());
        assertThat(notifications(compteBah)).isZero();

        jdbc.update("UPDATE univ_inscription SET statut = 'ANNULEE' WHERE id = ?", inscriptionAwa);
        appeler(awa, get(MIENS + fichier), null).andExpect(status().isNotFound());
    }

    @Test
    void unDocumentProgrammeResteMasqueJusquASaDate() throws Exception {
        JsonNode s = support(Map.of("titre", "Corrigé", "publieLe", MAINTENANT.plusDays(1).toString()), PDF).at("/supports/0");
        String id = s.get("id").asText();
        assertThat(s.get("publie").asBoolean()).isFalse();
        assertThat(lire(awa, get(MIENS + cours)).get("supports")).isEmpty();
        appeler(awa, get(MIENS + "/supports/" + id + "/fichier"), null).andExpect(status().isNotFound());
        annoncer();
        assertThat(notifications(compteAwa)).isZero();

        jdbc.update("UPDATE univ_support SET publie_le = now() - interval '1 minute' WHERE id = ?", UUID.fromString(id));
        assertThat(lire(awa, get(MIENS + cours)).get("supports")).hasSize(1);
        annoncer();
        annoncer();
        assertThat(notifications(compteAwa)).isEqualTo(1);

        assertThat(message(envoyer(professeur, COURS + cours + "/supports", Map.of("titre", "X", "lien", "https://exemple.test", "publieLe", MAINTENANT.plusYears(2).toString()), null)))
                .contains("année académique");
    }

    @Test
    void lesFormatsLeLienEtLaTailleSontControles() throws Exception {
        String adresse = COURS + cours + "/supports";
        assertThat(message(envoyer(professeur, adresse, Map.of("titre", "Vide"), null))).contains("Joignez un document");
        envoyer(professeur, adresse, Map.of("titre", "Piège", "lien", "javascript:alert(1)"), null).andExpect(status().isBadRequest());
        envoyer(professeur, adresse, Map.of("titre", "Vidéo", "lien", "https://exemple.test/video"), null).andExpect(status().isCreated());
        assertThat(message(envoyer(professeur, adresse, Map.of("titre", "Programme"), fichier("jeu.exe", "%PDF-".getBytes())))).contains("Format non accepté");
        assertThat(message(envoyer(professeur, adresse, Map.of("titre", "Déguisé"), fichier("cours.docx", "%PDF-1.4 test".getBytes())))).contains("ne correspond pas");
        // Certains navigateurs n'annoncent pas le type d'un fichier Office.
        envoyer(professeur, adresse, Map.of("titre", "Diapos"), fichier("cours.pptx", new byte[]{'P', 'K', 3, 4, 0, 0, 0, 0, 0, 0, 0, 0})).andExpect(status().isCreated());

        appeler(professeur, put(COURS + "/reglage"), Map.of("supportMo", 1, "depotMo", 1)).andExpect(status().isForbidden());
        appeler(direction, put(COURS + "/reglage"), Map.of("supportMo", 1, "depotMo", 1)).andExpect(status().isOk());
        byte[] lourd = new byte[1_100_000];
        System.arraycopy("%PDF-1.4".getBytes(), 0, lourd, 0, 8);
        assertThat(message(envoyer(professeur, adresse, Map.of("titre", "Lourd"), fichier("lourd.pdf", lourd)))).contains("1 Mo");
    }

    @Test
    void unDocumentDeGroupeOuDeSeanceNeVaQuASesEtudiants() throws Exception {
        assertThat(message(envoyer(professeur, COURS + cours + "/supports", Map.of("titre", "TD", "lien", "https://a.test", "groupeId", td1.toString()), null))).contains("ne vous est pas confié");
        affecter(keita, td2).andExpect(status().isNoContent());
        support(Map.of("titre", "Exercices TD2", "lien", "https://a.test", "groupeId", td2.toString()), null);
        assertThat(lire(awa, get(MIENS + cours)).get("supports")).isEmpty();
        assertThat(notifications(compteAwa)).isZero();

        UUID seance = seancePassee(keita, cm, 2);
        support(Map.of("titre", "Diapos du jour", "lien", "https://a.test", "seanceId", seance.toString()), null);
        JsonNode vu = lire(awa, get(MIENS + cours)).at("/supports");
        assertThat(vu.findValuesAsText("titre")).containsExactly("Diapos du jour");
        assertThat(vu.at("/0/cible").asText()).startsWith("CM1, séance du ");
        assertThat(message(envoyer(professeur, COURS + cours + "/supports", Map.of("titre", "X", "lien", "https://a.test", "seanceId", seancePassee(diarra, td1, 3).toString()), null)))
                .contains("pas l'une des vôtres");
    }

    @Test
    void chacunNeCorrigeQueLeSienEtLesAutresLisent() throws Exception {
        String id = support(Map.of("titre", "Chapitre 1"), PDF).at("/supports/0/id").asText();
        UUID compteDiarra = UUID.randomUUID();
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Diarra', 'Mariam', ?, ?, 'ENSEIGNANT', true, now())", compteDiarra, UNIVERSITE, "diarra." + compteDiarra, MOT_DE_PASSE);
        try {
            jdbc.update("UPDATE enseignant SET utilisateur_id = ? WHERE id = ?", compteDiarra, diarra);
            String collegue = jetonDe("diarra." + compteDiarra);
            assertThat(lire(collegue, get(COURS + cours)).at("/supports/0/modifiable").asBoolean()).isFalse();
            assertThat(message(envoyer(collegue, COURS + "/supports/" + id, Map.of("titre", "Autre"), null))).contains("Seul l'enseignant");
            assertThat(message(appeler(collegue, delete(COURS + "/supports/" + id), null))).contains("Seul l'enseignant");
            // Keita quitte le cours : ce qu'il a laissé revient à ceux qui restent.
            jdbc.update("DELETE FROM univ_affectation WHERE enseignant_id = ?", keita);
            appeler(professeur, get(COURS + cours), null).andExpect(status().isNotFound());
            envoyer(collegue, COURS + "/supports/" + id, Map.of("titre", "Chapitre 1, revu"), null).andExpect(status().isOk());
        } finally {
            jdbc.update("UPDATE enseignant SET utilisateur_id = NULL WHERE id = ?", diarra);
            jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteDiarra);
            jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteDiarra);
        }
        JsonNode vu = lire(responsable, get(COURS + cours));
        assertThat(vu.at("/supports/0/titre").asText()).isEqualTo("Chapitre 1, revu");
        assertThat(vu.get("redacteur").asBoolean()).isFalse();
        appeler(responsable, get(COURS + "/supports/" + id + "/fichier"), null).andExpect(status().isOk());
        appeler(responsable, delete(COURS + "/supports/" + id), null).andExpect(status().isForbidden());
        appeler(scolarite, get(COURS + cours), null).andExpect(status().isForbidden());
    }

    // --- Cahier de textes ---

    @Test
    void leCahierDeTextesDateLeContenuEtLeTravail() throws Exception {
        UUID faite = seancePassee(keita, cm, 2);
        UUID future = seancePassee(keita, cm, -2);
        LocalDate jour = LocalDate.now().minusDays(2);
        assertThat(message(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("seanceId", future, "contenu", "Les tris")))).contains("pas encore eu lieu");
        assertThat(message(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("contenu", "Les tris")))).contains("indiquez le jour");
        assertThat(message(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("seanceId", faite, "contenu", "Les tris", "travail", "Exercice 3")))).contains("pour quand");
        assertThat(message(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("seanceId", faite, "contenu", "Les tris", "travail", "Exercice 3", "travailPour", jour.minusDays(1)))))
                .contains("avant le cours");
        JsonNode apres = lireCorps(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("seanceId", faite, "contenu", "Les tris", "travail", "Exercice 3", "travailPour", jour.plusDays(7)))
                .andExpect(status().isCreated()));
        assertThat(apres.at("/cahier/0/jour").asText()).isEqualTo(jour.toString());
        assertThat(apres.at("/cours/seances").asInt()).isEqualTo(1);
        assertThat(apres.at("/cours/remplies").asInt()).isEqualTo(1);
        assertThat(message(appeler(professeur, post(COURS + cours + "/cahier"), Map.of("seanceId", faite, "contenu", "Encore")))).contains("déjà au cahier");

        String id = apres.at("/cahier/0/id").asText();
        jdbc.update("UPDATE univ_seance SET statut = 'REPORTEE', occupe = false WHERE id = ?", faite);
        appeler(professeur, put(COURS + "/cahier/" + id), Map.of("seanceId", faite, "contenu", "Les tris par insertion")).andExpect(status().isOk());
        JsonNode vu = lire(awa, get(MIENS + cours)).at("/cahier/0");
        assertThat(vu.get("contenu").asText()).isEqualTo("Les tris par insertion");
        assertThat(vu.get("jour").asText()).isEqualTo(jour.toString());
        appeler(professeur, delete(COURS + "/cahier/" + id), null).andExpect(status().isOk());
        assertThat(lire(awa, get(MIENS + cours)).get("cahier")).isEmpty();
    }

    // --- Devoirs ---

    @Test
    void lEtudiantRemetSonTravailEtRecoitUnAccuse() throws Exception {
        String devoir = devoir(MAINTENANT.plusDays(3), false);
        assertThat(notifications(compteAwa)).isEqualTo(1);
        assertThat(lire(awa, get(MIENS)).at("/0/aRemettre").asInt()).isEqualTo(1);
        JsonNode premier = remettre(awa, devoir).at("/devoirs/0/mien");
        assertThat(premier.get("numero").asText()).startsWith("DEV-").endsWith("-00001");
        assertThat(premier.get("empreinte").asText()).hasSize(64);
        JsonNode second = remettre(awa, devoir).at("/devoirs/0/mien");
        assertThat(second.get("numero").asText()).endsWith("-00002");
        assertThat(lire(awa, get(MIENS)).at("/0/aRemettre").asInt()).isZero();
        assertThat(texte(appeler(awa, get(MIENS + "/depots/" + second.get("id").asText() + "/accuse"), null))).contains("ACCUSÉ DE DÉPÔT", "P-0001", "Exercices sur les tris", second.get("numero").asText(),
                second.get("empreinte").asText());

        deposer(bah, devoir).andExpect(status().isNotFound());
        appeler(bah, get(MIENS + "/depots/" + second.get("id").asText() + "/fichier"), null).andExpect(status().isNotFound());

        JsonNode detail = lire(professeur, get(COURS + "/devoirs/" + devoir));
        assertThat(detail.get("depots")).hasSize(1);
        assertThat(detail.at("/depots/0/etudiant").asText()).isEqualTo("Awa Diallo");
        assertThat(detail.get("manquants")).isEmpty();
        assertThat(message(appeler(professeur, delete(COURS + "/devoirs/" + devoir), null))).contains("déjà remis");
        String depot = second.get("id").asText();
        assertThat(appeler(professeur, get(COURS + "/depots/" + depot + "/fichier"), null).andExpect(status().isOk()).andReturn().getResponse().getHeader("Content-Disposition")).contains("P-0001_");
        appeler(professeur, post(COURS + "/depots/" + depot + "/retour"), Map.of("retour", "Bon travail, revoyez la question 2.")).andExpect(status().isOk());
        assertThat(lire(awa, get(MIENS + cours)).at("/devoirs/0/mien/retour").asText()).startsWith("Bon travail");
        assertThat(message(deposer(awa, devoir))).contains("déjà répondu");
    }

    @Test
    void laDateLimiteFermeLeDepotOuMarqueLeRetard() throws Exception {
        assertThat(message(envoyer(professeur, COURS + cours + "/devoirs", Map.of("titre", "X", "consigne", "Y", "limite", MAINTENANT.minusHours(1).toString()), null))).contains("déjà passée");
        assertThat(message(envoyer(professeur, COURS + cours + "/devoirs", Map.of("titre", "X", "limite", MAINTENANT.plusDays(1).toString()), null))).contains("consigne");
        String ferme = devoir(MAINTENANT.plusDays(3), false);
        String souple = devoir(MAINTENANT.plusDays(3), true);
        jdbc.update("UPDATE univ_devoir SET publie_le = now() - interval '5 days', limite = now() - interval '1 hour'");
        assertThat(message(deposer(awa, ferme))).contains("date limite est passée");
        JsonNode mien = null;
        for (JsonNode d : remettre(awa, souple).get("devoirs")) {
            mien = d.get("id").asText().equals(souple) ? d.get("mien") : mien;
        }
        assertThat(mien.get("enRetard").asBoolean()).isTrue();
        assertThat(message(deposer(awa, souple))).contains("ne se remplace plus");
        // L'enseignant repousse la date : les étudiants sont prévenus et peuvent remettre.
        int avant = notifications(compteAwa);
        envoyer(professeur, COURS + "/devoirs/" + ferme, Map.of("titre", "Exercices sur les tris", "consigne", "Les trois premiers", "limite", MAINTENANT.plusDays(2).toString()), null).andExpect(status().isOk());
        assertThat(notifications(compteAwa)).isEqualTo(avant + 1);
        remettre(awa, ferme);
    }

    @Test
    void ceuxQuiNOntRienRemisSontRappelesLaVeille() throws Exception {
        String devoir = devoir(MAINTENANT.plusDays(3), false);
        annoncer();
        assertThat(notifications(compteAwa)).isEqualTo(1);
        jdbc.update("UPDATE univ_devoir SET limite = now() + interval '20 hours'");
        annoncer();
        annoncer();
        assertThat(notifications(compteAwa)).isEqualTo(2);
        jdbc.update("UPDATE univ_devoir SET rappele_le = NULL");
        remettre(awa, devoir);
        annoncer();
        assertThat(notifications(compteAwa)).isEqualTo(2);
    }

    @Test
    void uneAnneeClotureeNeSeModifiePlus() throws Exception {
        String id = support(Map.of("titre", "Chapitre 1"), PDF).at("/supports/0/id").asText();
        jdbc.update("UPDATE univ_annee SET etat = 'CLOTUREE' WHERE annee_id = ?", annee);
        envoyer(professeur, COURS + "/supports/" + id, Map.of("titre", "X"), null).andExpect(status().isConflict());
        envoyer(professeur, COURS + cours + "/supports", Map.of("titre", "X", "lien", "https://a.test"), null).andExpect(status().isConflict());
        assertThat(lire(professeur, get(COURS + cours)).get("redacteur").asBoolean()).isFalse();
    }

    // --- Aides ---

    private void annoncer() {
        TenantContext.set(UNIVERSITE);
        annonce.annoncer();
        TenantContext.clear();
    }

    private JsonNode support(Map<String, String> champs, MockMultipartFile fichier) throws Exception {
        return lireCorps(envoyer(professeur, COURS + cours + "/supports", champs, fichier).andExpect(status().isCreated()));
    }

    private String devoir(LocalDateTime limite, boolean retard) throws Exception {
        List<String> avant = jdbc.queryForList("SELECT CAST(id AS text) FROM univ_devoir", String.class);
        envoyer(professeur, COURS + cours + "/devoirs", Map.of("titre", "Exercices sur les tris", "consigne", "Les trois premiers", "limite", limite.toString(), "retardAccepte", String.valueOf(retard)), null)
                .andExpect(status().isCreated());
        return jdbc.queryForList("SELECT CAST(id AS text) FROM univ_devoir", String.class).stream().filter(id -> !avant.contains(id)).findFirst().orElseThrow();
    }

    private JsonNode remettre(String jeton, String devoir) throws Exception {
        return lireCorps(deposer(jeton, devoir).andExpect(status().isCreated()));
    }

    private ResultActions deposer(String jeton, String devoir) throws Exception {
        return envoyer(jeton, MIENS + "/devoirs/" + devoir + "/depot", Map.of("commentaire", "Voici"), PDF);
    }

    private ResultActions envoyer(String jeton, String adresse, Map<String, String> champs, MockMultipartFile fichier) throws Exception {
        MockMultipartHttpServletRequestBuilder requete = multipart(adresse);
        new HashMap<>(champs).forEach(requete::param);
        if (fichier != null) {
            requete.file(fichier);
        }
        return mockMvc.perform(requete.header("Authorization", jeton));
    }

    private static MockMultipartFile fichier(String nom, byte[] contenu) {
        return new MockMultipartFile("fichier", nom, "", contenu);
    }

    /** Séance publiée, il y a ce nombre de jours. */
    private UUID seancePassee(UUID enseignant, UUID groupe, int jours) {
        UUID id = UUID.randomUUID();
        LocalDateTime debut = LocalDate.now().minusDays(jours).atTime(8, 0);
        jdbc.update("INSERT INTO univ_seance (id, etablissement_id, annee_id, serie_id, ec_id, enseignant_id, salle_id, type, debut, fin, statut, occupe, publiee) VALUES (?, ?, ?, ?, ?, ?, ?, 'CM', ?, ?, 'PLANIFIEE', true, true)",
                id, UNIVERSITE, annee, UUID.randomUUID(), ec, enseignant, grande, debut, debut.plusHours(2));
        jdbc.update("INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, debut, fin, occupe) VALUES (?, ?, ?, ?, ?, true)", UNIVERSITE, id, groupe, debut, debut.plusHours(2));
        return id;
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private static String texte(ResultActions reponse) throws Exception {
        try (PDDocument document = PDDocument.load(reponse.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
