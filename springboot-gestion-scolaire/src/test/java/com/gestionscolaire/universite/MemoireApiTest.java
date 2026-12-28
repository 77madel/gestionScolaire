package com.gestionscolaire.universite;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Stages, mémoires et soutenances (EF-STG-01 à 09). */
class MemoireApiTest extends PlanningTestBase {

    private static final String STAGES = API + "/stages";
    private static final String MEMOIRES = API + "/memoires";
    private static final String MIEN = API + "/mon-memoire";
    private static final String THEME = "Gestion des stocks dans les pharmacies de Bamako";
    private static final MockMultipartFile PDF = new MockMultipartFile("fichier", "manuscrit.pdf", "application/pdf", "%PDF-1.4 test".getBytes());

    private final UUID compteBah = UUID.randomUUID();
    private String awa;
    private String bah;
    private String enseignant;
    private UUID ecMemoire;

    /** Le cours du mémoire est au semestre 2 : les crédits du premier sont exigés. Awa n'en a aucun. */
    @BeforeEach
    void preparerMemoires() throws Exception {
        ecMemoire = ec(maquette, "UE9", "Mémoire de fin d'études", null);
        jdbc.update("UPDATE univ_ue SET semestre = 2 WHERE code = 'UE9'");
        awa = jetonDe("awa.planning");
        enseignant = jetonDe("keita.planning");
    }

    // --- Stages ---

    @Test
    void uneConventionSeSuitJusquALaSignature() throws Exception {
        String entreprise = entreprise("Sotelma");
        assertThat(message(appeler(scolarite, post(STAGES + "/entreprises"), entrepriseDto(" SOTELMA ")))).contains("déjà enregistrée");
        Map<String, Object> dto = stageDto(entreprise);
        dto.put("matricule", "INCONNU");
        assertThat(message(appeler(scolarite, post(STAGES), dto))).contains("Aucun étudiant");
        dto = stageDto(entreprise);
        dto.put("fin", JOUR.plusYears(1).toString());
        assertThat(message(appeler(scolarite, post(STAGES), dto))).contains("pendant l'année");
        JsonNode s = creer(scolarite, "/stages", stageDto(entreprise));
        String id = s.get("id").asText();
        assertThat(s.get("numero").asText()).startsWith("STG-").endsWith("-00001");
        assertThat(s.get("encadreur").asText()).isEqualTo("Oumar Keita");
        assertThat(message(appeler(scolarite, post(STAGES), stageDto(entreprise)))).contains("déjà en stage");
        assertThat(titres(compteAwa)).containsExactly("Convention de stage prête");
        assertThat(titres(compteKeita)).containsExactly("Stage à encadrer");

        assertThat(message(signer(id, "ETUDIANT", JOUR.plusDays(1)))).contains("futur");
        signer(id, "ETUDIANT", JOUR).andExpect(status().isOk());
        assertThat(message(appeler(scolarite, put(STAGES + "/" + id), stageDto(entreprise)))).contains("déjà signé");
        signer(id, "ENTREPRISE", JOUR).andExpect(status().isOk());
        assertThat(lireCorps(signer(id, "UNIVERSITE", JOUR)).get("signee").asBoolean()).isTrue();
        assertThat(titres(compteAwa)).contains("Convention de stage signée");
        mockMvc.perform(multipart(STAGES + "/" + id + "/fichier").file(PDF).header("Authorization", scolarite)).andExpect(status().isOk());

        assertThat(lire(awa, get(MIEN)).at("/stages/0/entreprise").asText()).isEqualTo("Sotelma");
        byte[] convention = appeler(awa, get(MIEN + "/stages/" + id + "/convention"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(texte(convention)).contains("Sotelma", "Awa Diallo", "P-0001", "Signé le");
        appeler(awa, get(MIEN + "/stages/" + id + "/fichier"), null).andExpect(status().isOk());
        appeler(bah(), get(MIEN + "/stages/" + id + "/convention"), null).andExpect(status().isNotFound());
        appeler(awa, get(STAGES + "?anneeId=" + annee), null).andExpect(status().isForbidden());

        appeler(scolarite, post(STAGES + "/" + id + "/annuler"), Map.of("motif", "Entreprise fermée")).andExpect(status().isOk());
        assertThat(message(signer(id, "ETUDIANT", JOUR))).contains("annulé");
        // Une entreprise archivée n'accueille plus personne.
        appeler(scolarite, post(STAGES + "/entreprises/" + entreprise + "/archivage?archivee=true"), null).andExpect(status().isOk());
        assertThat(message(appeler(scolarite, post(STAGES), stageDto(entreprise)))).contains("archivée");
    }

    @Test
    void laDirectionRegleLesConditionsEtLaConvention() throws Exception {
        Map<String, Object> reglage = reglage();
        reglage.put("convention", "Entre {universite} et {societe}.");
        assertThat(message(appeler(direction, put(STAGES + "/reglage"), reglage))).contains("{societe}").contains("{entreprise}");
        reglage.put("convention", "Accord avec {entreprise} pour {etudiant}.");
        appeler(scolarite, put(STAGES + "/reglage"), reglage).andExpect(status().isForbidden());
        appeler(direction, put(STAGES + "/reglage"), reglage).andExpect(status().isOk());
        String id = creer(scolarite, "/stages", stageDto(entreprise("Sotelma"))).get("id").asText();
        assertThat(texte(appeler(responsable, get(STAGES + "/" + id + "/convention"), null).andReturn().getResponse().getContentAsByteArray())).contains("Accord avec Sotelma pour Awa Diallo.");
    }

    // --- Thème et directeur ---

    @Test
    void unThemeProcheEstSignaleAvantDEtreValide() throws Exception {
        String premier = theme(awa, THEME);
        assertThat(lire(awa, get(MIEN)).at("/dossier/proches")).isEmpty();
        String second = theme(bah(), "Pharmacies de Bamako : la gestion du stock");
        JsonNode vuParBah = lire(bah, get(MIEN));
        assertThat(vuParBah.at("/dossier/proches/0/theme").asText()).isEqualTo(THEME);
        assertThat(vuParBah.at("/dossier/proches/0/etudiant").isNull()).isTrue();
        assertThat(lire(responsable, get(MEMOIRES + "/" + second)).at("/proches/0/etudiant").asText()).isEqualTo("Awa Diallo");
        assertThat(message(valider(second, diarra, false))).contains("ressemble").contains("Awa Diallo");
        valider(second, diarra, true).andExpect(status().isOk());

        assertThat(message(appeler(responsable, post(MEMOIRES + "/" + premier + "/decision"), Map.of("accepte", false)))).contains("pourquoi");
        appeler(responsable, post(MEMOIRES + "/" + premier + "/decision"), Map.of("accepte", false, "motif", "Sujet trop large")).andExpect(status().isOk());
        assertThat(lire(awa, get(MIEN)).at("/dossier/memoire/decisionMotif").asText()).isEqualTo("Sujet trop large");
        // Un thème refusé se corrige.
        assertThat(theme(awa, "Qualité de l'eau à Ségou")).isEqualTo(premier);
        appeler(scolarite, post(MEMOIRES + "/" + premier + "/decision"), Map.of("accepte", true)).andExpect(status().isForbidden());
        valider(premier, keita, false).andExpect(status().isOk());
        assertThat(message(appeler(awa, put(MIEN + "/theme"), themeDto(THEME)))).contains("validé");
    }

    @Test
    void unDirecteurNeDepassePasSonPlafondEtNeVoitQueLesSiens() throws Exception {
        Map<String, Object> reglage = reglage();
        reglage.put("plafond", 1);
        appeler(direction, put(STAGES + "/reglage"), reglage).andExpect(status().isOk());
        String premier = theme(awa, THEME);
        String second = theme(bah(), "Qualité de l'eau à Ségou");
        JsonNode choix = lire(responsable, get(MEMOIRES + "/" + premier + "/choix"));
        assertThat(choix.get("cours")).hasSize(2);
        assertThat(choix.at("/cours/1/propose").asBoolean()).isTrue();
        valider(premier, keita, false).andExpect(status().isOk());
        assertThat(message(valider(second, keita, false))).contains("encadre déjà 1").contains("maximum est de 1");
        assertThat(lire(enseignant, get(MEMOIRES))).hasSize(1);
        appeler(enseignant, get(MEMOIRES + "/" + second), null).andExpect(status().isNotFound());
        appeler(enseignant, get(MEMOIRES + "/" + premier + "/choix"), null).andExpect(status().isForbidden());
        valider(second, diarra, false).andExpect(status().isOk());
        // Changer de directeur garde le thème.
        assertThat(message(valider(premier, diarra, false))).contains("encadre déjà 1");
    }

    // --- Encadrement, conditions, soutenance ---

    @Test
    void duManuscritALaBibliotheque() throws Exception {
        String id = theme(awa, THEME);
        assertThat(message(deposer(awa))).contains("d'abord être validé");
        valider(id, keita, false).andExpect(status().isOk());
        assertThat(titres(compteKeita)).containsExactly("Mémoire à diriger");
        assertThat(message(rendezVous(id, JOUR.plusDays(1)))).contains("a eu lieu");
        rendezVous(id, JOUR).andExpect(status().isOk());
        assertThat(lire(awa, get(MIEN)).at("/dossier/rendezVous/0/compteRendu").asText()).isEqualTo("Plan revu");

        assertThat(message(avis(id, true, null))).contains("pas encore déposé");
        MockMultipartFile image = new MockMultipartFile("fichier", "a.png", "image/png", "x".getBytes());
        assertThat(message(mockMvc.perform(multipart(MIEN + "/versions").file(image).header("Authorization", awa)))).contains("PDF");
        deposer(awa).andExpect(status().isCreated());
        assertThat(message(avis(id, false, " "))).contains("reprendre");
        avis(id, true, null).andExpect(status().isOk());
        deposer(awa).andExpect(status().isCreated());
        // L'avis portait sur la version 1 : la version 2 en demande un autre.
        assertThat(message(autoriser(responsable, id, null))).contains("version 1").contains("30 crédits manquent (S1)");
        avis(id, true, "Bon travail").andExpect(status().isOk());
        JsonNode detail = lire(enseignant, get(MEMOIRES + "/" + id));
        assertThat(detail.get("versions")).hasSize(2);
        appeler(enseignant, get(MEMOIRES + "/" + id + "/versions/" + detail.at("/versions/1/id").asText()), null).andExpect(status().isOk());
        assertThat(message(autoriser(responsable, id, "Semestre en cours de validation"))).contains("réservé à la direction");
        autoriser(direction, id, "Semestre en cours de validation").andExpect(status().isOk());
        assertThat(message(deposer(awa))).contains("autorisée");

        UUID traore = enseignant("Traore", null);
        assertThat(message(planifier(id, grande, JOUR, 0, List.of(membre("PRESIDENT", diarra), membre("RAPPORTEUR", keita))))).contains("au moins 3");
        assertThat(message(planifier(id, grande, JOUR, 0, List.of(membre("EXAMINATEUR", diarra), membre("RAPPORTEUR", keita), membre("EXAMINATEUR", traore))))).contains("président");
        List<Map<String, Object>> jury = List.of(membre("PRESIDENT", keita), membre("RAPPORTEUR", diarra), Map.of("fonction", "EXAMINATEUR", "nom", "Mme Sy, Sotelma"));
        planifier(id, grande, JOUR.plusDays(1), 8, jury).andExpect(status().isOk());
        assertThat(titres(compteAwa)).contains("Soutenance autorisée", "Soutenance planifiée");
        assertThat(message(noter(enseignant, id, 15))).contains("ensuite");
        planifier(id, grande, JOUR, 0, jury).andExpect(status().isOk());

        appeler(scolarite, post(MEMOIRES + "/" + id + "/note"), Map.of("note", 25)).andExpect(status().isBadRequest());
        assertThat(message(noter(scolarite, id, 15))).contains("président");
        JsonNode soutenu = lireCorps(noter(enseignant, id, 15).andExpect(status().isOk())).at("/memoire/soutenance");
        assertThat(soutenu.get("numero").asText()).startsWith("PVS-");
        assertThat(soutenu.get("mention").asText()).isEqualTo("Bien");
        assertThat(texte(appeler(scolarite, get(MEMOIRES + "/" + id + "/pv"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()))
                .contains("15 / 20", "Bien", "Mme Sy, Sotelma", THEME);

        // La note alimente le cours, et la feuille de notes ne la change pas.
        Map<String, Object> epreuve = jdbc.queryForMap("SELECT e.id, e.type, e.poids, n.valeur, n.version FROM univ_evaluation e JOIN univ_note n ON n.evaluation_id = e.id WHERE e.ec_id = ?", ecMemoire);
        assertThat(epreuve.get("type")).isEqualTo("EXAMEN");
        assertThat(epreuve.get("poids")).isEqualTo(100);
        assertThat(epreuve.get("valeur").toString()).isEqualTo("15.00");
        noter(enseignant, id, 16).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT valeur FROM univ_note", Double.class)).isEqualTo(16);
        appeler(direction, put(API + "/evaluations/reglage"), Map.of("regles", reglesDeCalcul(10, 40, 60), "delaiSaisieJours", 15, "saisieParPersonnel", true))
                .andExpect(status().isOk());
        JsonNode refus = lireCorps(appeler(responsable, put(API + "/evaluations/epreuves/" + epreuve.get("id") + "/notes"),
                Map.of("notes", List.of(Map.of("inscriptionId", inscriptionAwa, "etat", "NOTE", "valeur", 20, "version", 2)))));
        assertThat(refus.toString()).contains("jury de soutenance");

        assertThat(message(transmettre(id))).contains("version finale");
        deposer(awa).andExpect(status().isCreated());
        assertThat(message(transmettre(id))).contains("accord");
        appeler(awa, post(MIEN + "/accord"), Map.of("diffusion", "CONFIDENTIEL")).andExpect(status().isOk());
        transmettre(id).andExpect(status().isOk());
        JsonNode fini = lire(awa, get(MIEN)).get("dossier");
        assertThat(fini.at("/versions/0/finale").asBoolean()).isTrue();
        assertThat(fini.at("/memoire/diffusion").asText()).isEqualTo("CONFIDENTIEL");
        assertThat(message(deposer(awa))).contains("bibliothèque");
        assertThat(message(noter(enseignant, id, 12))).contains("bibliothèque");
    }

    @Test
    void uneSalleOuUnJuryDejaPrisEstRefuse() throws Exception {
        String premier = autorisee(awa, THEME, keita);
        String second = autorisee(bah(), "Qualité de l'eau à Ségou", diarra);
        LocalDate jour = LUNDI;
        placer(seance(cm, keita, grande, jour, 8, 10));
        assertThat(message(planifier(premier, grande, jour, 9, List.of(membre("PRESIDENT", diarra))))).contains("Amphi").contains("Algorithmique");
        assertThat(message(planifier(premier, petite, jour, 9, List.of(membre("PRESIDENT", keita))))).contains("Oumar Keita");
        planifier(premier, petite, jour, 14, List.of(membre("PRESIDENT", keita))).andExpect(status().isOk());
        assertThat(message(planifier(second, petite, jour, 14, List.of(membre("PRESIDENT", diarra))))).contains("soutenance occupe la salle S12");
        assertThat(message(planifier(second, grande, jour, 14, List.of(membre("PRESIDENT", keita))))).contains("Oumar Keita est dans un jury");
        // Déplacer une soutenance ne la met pas en conflit avec elle-même.
        planifier(premier, petite, jour, 15, List.of(membre("PRESIDENT", keita))).andExpect(status().isOk());
        assertRefus(seance(cm, keita, grande, jour, 15, 16), "jury de soutenance");
        assertRefus(seance(td1, diarra, petite, jour, 15, 16), "soutenance occupe");

        appeler(responsable, post(MEMOIRES + "/" + premier + "/autorisation/retrait"), Map.of("motif", "Jury à revoir")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_soutenance", Integer.class)).isZero();
        assertThat(titres(compteAwa)).contains("Soutenance annulée");
        planifier(second, petite, jour, 15, List.of(membre("PRESIDENT", keita))).andExpect(status().isOk());
    }

    @Test
    void laNoteNEcraseJamaisUneNoteSaisieNiUnCoursVerrouille() throws Exception {
        String id = autorisee(awa, THEME, keita);
        planifier(id, grande, JOUR, 0, List.of(membre("PRESIDENT", keita))).andExpect(status().isOk());
        UUID epreuve = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_evaluation (id, etablissement_id, annee_id, ec_id, ec_code, type, intitule, date_epreuve, poids, bareme) VALUES (?, ?, ?, ?, 'ECUE9', 'EXAMEN', 'Oral', ?, 100, 40)",
                epreuve, UNIVERSITE, annee, ecMemoire, JOUR);
        jdbc.update("INSERT INTO univ_note (etablissement_id, evaluation_id, inscription_id, etat, valeur, version, saisie_le) VALUES (?, ?, ?, 'NOTE', 10, 1, now())",
                UNIVERSITE, epreuve, inscriptionAwa);
        assertThat(message(noter(enseignant, id, 15))).contains("déjà saisie");
        jdbc.update("DELETE FROM univ_note");
        jdbc.update("INSERT INTO univ_controle_notes (etablissement_id, annee_id, ec_code, session, statut) VALUES (?, ?, 'ECUE9', 1, 'VERROUILLE')", UNIVERSITE, annee);
        assertThat(message(noter(enseignant, id, 15))).contains("verrouillées");
        jdbc.update("DELETE FROM univ_controle_notes");
        // La seule épreuve du cours reçoit la note, à son barème.
        noter(enseignant, id, 15).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT valeur FROM univ_note", Double.class)).isEqualTo(30);
    }

    // --- Aides ---

    private String bah() throws Exception {
        if (bah == null) {
            jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                    + "VALUES (?, ?, 'Bah', 'Issa', ?, ?, 'ELEVE', true, now())", compteBah, UNIVERSITE, "bah." + compteBah, MOT_DE_PASSE);
            etudiant("P-0002", "Bah", "Issa", compteBah);
            bah = jetonDe("bah." + compteBah);
        }
        return bah;
    }

    @AfterEach
    void retirerBah() {
        jdbc.update("UPDATE eleve SET utilisateur_id = NULL WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteBah);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteBah);
    }

    /** Rien n'est exigé, et un président suffit. */
    private String autorisee(String etudiant, String theme, UUID directeur) throws Exception {
        Map<String, Object> reglage = reglage();
        reglage.putAll(Map.of("avisExige", false, "creditsExiges", false, "fraisExiges", false, "juryMinimum", 1));
        appeler(direction, put(STAGES + "/reglage"), reglage).andExpect(status().isOk());
        String id = theme(etudiant, theme);
        valider(id, directeur, false).andExpect(status().isOk());
        deposer(etudiant).andExpect(status().isCreated());
        autoriser(responsable, id, null).andExpect(status().isOk());
        return id;
    }

    private Map<String, Object> entrepriseDto(String nom) {
        return Map.of("nom", nom, "adresse", "Bamako, ACI 2000", "representant", "Fatou Coulibaly");
    }

    private String entreprise(String nom) throws Exception {
        return creer(scolarite, "/stages/entreprises", entrepriseDto(nom)).get("id").asText();
    }

    private Map<String, Object> stageDto(String entreprise) {
        return new HashMap<>(Map.of("anneeId", annee, "matricule", "P-0001", "entrepriseId", entreprise, "encadreurId", keita, "sujet", "Réseau interne",
                "debut", JOUR.plusDays(5).toString(), "fin", JOUR.plusDays(60).toString(), "maitre", "Seydou Sangaré"));
    }

    private ResultActions signer(String id, String partie, LocalDate date) throws Exception {
        return appeler(scolarite, post(STAGES + "/" + id + "/signature"), Map.of("partie", partie, "date", date.toString()));
    }

    private Map<String, Object> reglage() throws Exception {
        return objectMapper.convertValue(lire(direction, get(STAGES + "/reglage")), new TypeReference<HashMap<String, Object>>() { });
    }

    private Map<String, Object> themeDto(String theme) {
        return Map.of("genre", "MEMOIRE", "theme", theme, "resume", "Résumé du travail prévu.");
    }

    private String theme(String jeton, String theme) throws Exception {
        return lireCorps(appeler(jeton, put(MIEN + "/theme"), themeDto(theme)).andExpect(status().isOk())).at("/dossier/memoire/id").asText();
    }

    private ResultActions valider(String id, UUID directeur, boolean confirme) throws Exception {
        return appeler(responsable, post(MEMOIRES + "/" + id + "/decision"), Map.of("accepte", true, "ecId", ecMemoire, "directeurId", directeur, "confirme", confirme));
    }

    private ResultActions rendezVous(String id, LocalDate jour) throws Exception {
        return appeler(enseignant, post(MEMOIRES + "/" + id + "/rendez-vous"), Map.of("jour", jour.toString(), "compteRendu", "Plan revu", "prochain", jour.plusDays(7).toString()));
    }

    private ResultActions deposer(String jeton) throws Exception {
        return mockMvc.perform(multipart(MIEN + "/versions").file(PDF).param("commentaire", "Relu").header("Authorization", jeton));
    }

    private ResultActions avis(String id, boolean favorable, String commentaire) throws Exception {
        return appeler(enseignant, post(MEMOIRES + "/" + id + "/avis"), commentaire == null ? Map.of("favorable", favorable) : Map.of("favorable", favorable, "commentaire", commentaire));
    }

    private ResultActions autoriser(String jeton, String id, String derogation) throws Exception {
        return appeler(jeton, post(MEMOIRES + "/" + id + "/autorisation"), derogation == null ? Map.of() : Map.of("derogation", derogation));
    }

    private static Map<String, Object> membre(String fonction, UUID enseignant) {
        return Map.of("fonction", fonction, "enseignantId", enseignant);
    }

    private ResultActions planifier(String id, UUID salle, LocalDate jour, int heure, List<Map<String, Object>> jury) throws Exception {
        return appeler(scolarite, put(MEMOIRES + "/" + id + "/soutenance"), Map.of("salleId", salle, "jour", jour.toString(), "debut", String.format("%02d:00", heure),
                "fin", String.format("%02d:00", heure + 1), "jury", jury));
    }

    private ResultActions noter(String jeton, String id, int note) throws Exception {
        return appeler(jeton, post(MEMOIRES + "/" + id + "/note"), Map.of("note", note));
    }

    private ResultActions transmettre(String id) throws Exception {
        return appeler(scolarite, post(MEMOIRES + "/" + id + "/transmission"), null);
    }

    private static String texte(byte[] pdf) throws Exception {
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private List<String> titres(UUID compte) {
        return jdbc.queryForList("SELECT titre FROM notification_interne WHERE destinataire_utilisateur_id = ? ORDER BY date_creation", String.class, compte);
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }
}
