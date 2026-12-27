package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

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

/** Prérequis entre UE, programmes détaillés et équivalences (EF-MAQ-05, EF-MAQ-09, EF-ADM-10, RG-EVA-05). */
class ProgrammeApiTest extends PlanningTestBase {

    private static final byte[] PDF = "%PDF-1.4 décision".getBytes();

    private UUID ue1;
    private UUID ue2;

    /** Le semestre 1 a deux UE de 15 crédits : UE1, enseignée par Keita, et UE2. */
    @BeforeEach
    void preparerProgramme() {
        ue1 = ue(ec);
        ue2 = ue(ec(maquette, "UE2", "Analyse", null));
    }

    // --- Prérequis ---

    @Test
    void unPrerequisSePlaceDansUnSemestrePrecedent() throws Exception {
        String brouillon = creer(responsable, "/maquettes", Map.of("formationId", formation, "promotion", "2027-2028")).get("id").asText();
        String algo = creer(responsable, "/maquettes/" + brouillon + "/ue", ue("ALGO", 15, "FONDAMENTALE", null)).at("/semestres/0/ues/0/ue/id").asText();
        assertThat(message(appeler(responsable, post(API + "/maquettes/" + brouillon + "/ue"), avecPrerequis("BDD", 1, algo)))).contains("semestre précédent");
        assertThat(message(appeler(responsable, post(API + "/maquettes/" + brouillon + "/ue"), avecPrerequis("BDD", 2, ue1.toString())))).contains("n'est plus dans cette maquette");
        JsonNode bdd = creer(responsable, "/maquettes/" + brouillon + "/ue", avecPrerequis("BDD", 2, algo)).at("/semestres/1/ues/0/ue");
        assertThat(bdd.get("prerequis")).singleElement().extracting(JsonNode::asText).isEqualTo(algo);

        // L'UE requise ne passe pas après, et ne disparaît pas sans que le prérequis soit retiré.
        Map<String, Object> plusTard = ue("ALGO", 15, "FONDAMENTALE", null);
        plusTard.put("semestre", 2);
        assertThat(message(appeler(responsable, put(API + "/maquettes/ue/" + algo), plusTard))).contains("« BDD »");
        assertThat(message(appeler(responsable, delete(API + "/maquettes/ue/" + algo), null))).contains("prérequis de BDD");

        // La copie garde le prérequis entre ses propres UE, et le programme de ses EC.
        String ecAlgo = creer(responsable, "/maquettes/ue/" + algo + "/ec", Map.of("code", "ALGO1", "intitule", "Algorithmique", "coefficient", 1, "heuresCm", 20, "heuresTd", 0, "heuresTp", 0,
                "heuresTpe", 0)).at("/semestres/0/ues/0/ecs/0/id").asText();
        programmer(responsable, ecAlgo, "Écrire un algorithme simple").andExpect(status().isOk());
        JsonNode copie = creer(responsable, "/maquettes/" + brouillon + "/dupliquer", Map.of("promotion", "2028-2029"));
        String algoCopie = copie.at("/semestres/0/ues/0/ue/id").asText();
        assertThat(algoCopie).isNotEqualTo(algo);
        assertThat(copie.at("/semestres/1/ues/0/ue/prerequis/0").asText()).isEqualTo(algoCopie);
        assertThat(copie.at("/semestres/0/ues/0/ecs/0/syllabus").asBoolean()).isTrue();

        appeler(responsable, put(API + "/maquettes/ue/" + bdd.get("id").asText()), avecPrerequis("BDD", 2)).andExpect(status().isOk());
        appeler(responsable, delete(API + "/maquettes/ue/" + algo), null).andExpect(status().isOk());
        appeler(responsable, delete(API + "/maquettes/" + copie.get("id").asText()), null).andExpect(status().isNoContent());
    }

    @Test
    void unPrerequisManquantEstSignaleOuBloqueSelonLaFormation() throws Exception {
        UUID avancee = ue3("UE1");
        UUID suivante = anneeSuivante();
        juger("DETTE", "NON_VALIDEE", "VALIDEE");
        String id = reinscrire(suivante, 2);
        JsonNode manquant = suivie(id, avancee).get("prerequis");
        assertThat(manquant).hasSize(1);
        assertThat(manquant.at("/0/code").asText()).isEqualTo("UE1");
        assertThat(manquant.at("/0/etat").asText()).isEqualTo("NON_ACQUISE");

        // Bloquant : la validation attend une autorisation de la direction.
        jdbc.update("UPDATE univ_maquette SET prerequis_bloquants = true WHERE id = ?", maquette);
        String inscription = API + "/inscriptions/" + id;
        assertThat(message(appeler(scolarite, post(inscription + "/valider"), null))).contains("UE3 demande UE1");
        appeler(scolarite, post(inscription + "/prerequis"), Map.of("motif", "Cours du soir")).andExpect(status().isForbidden());
        JsonNode autorisee = lireCorps(appeler(direction, post(inscription + "/prerequis"), Map.of("motif", "Cours du soir")).andExpect(status().isOk()));
        assertThat(autorisee.get("prerequisPar").asText()).isNotBlank();
        appeler(scolarite, post(inscription + "/valider"), null).andExpect(status().isOk());
    }

    @Test
    void unPrerequisSansResultatNeBloqueJamais() throws Exception {
        UUID avancee = ue3("UE1");
        jdbc.update("UPDATE univ_maquette SET prerequis_bloquants = true WHERE id = ?", maquette);
        String id = reinscrire(anneeSuivante(), 2);
        assertThat(suivie(id, avancee).at("/prerequis/0/etat").asText()).isEqualTo("INCONNUE");
        // Une équivalence le donne pour acquis.
        reconnaitre(responsable, UUID.fromString(id), null, ue1).andExpect(status().isCreated());
        assertThat(suivie(id, avancee).get("prerequis")).isEmpty();
        appeler(scolarite, post(API + "/inscriptions/" + id + "/valider"), null).andExpect(status().isOk());
    }

    // --- Équivalences ---

    @Test
    void uneUeReconnueNeSeSuitPlus() throws Exception {
        String awa = jetonDe("awa.planning");
        UUID bah = etudiant("P-0002", "Bah", "Issa", null);
        assertThat(lire(awa, get(API + "/mes-cours"))).hasSize(2);
        assertThat(lire(scolarite, get(equivalences())).get("possibles")).hasSize(2);
        reconnaitre(scolarite, inscriptionAwa, "12.5", ue1).andExpect(status().isForbidden());
        reconnaitre(responsable, inscriptionAwa, "21", ue1).andExpect(status().isBadRequest());

        JsonNode e = lireCorps(reconnaitre(responsable, inscriptionAwa, "12.5", ue1).andExpect(status().isCreated()));
        assertThat(e.get("credits").asInt()).isEqualTo(15);
        assertThat(e.at("/equivalences/0/ues/0/code").asText()).isEqualTo("UE1");
        assertThat(e.get("possibles")).hasSize(1);
        assertThat(message(reconnaitre(responsable, inscriptionAwa, null, ue1))).contains("déjà acquise");
        String decision = e.at("/equivalences/0/id").asText();
        assertThat(appeler(scolarite, get(equivalences() + "/" + decision + "/fichier"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).isEqualTo(PDF);

        // Ni cours, ni appel, ni note pour elle dans cette UE.
        assertThat(lire(awa, get(API + "/mes-cours"))).singleElement().satisfies(c -> assertThat(c.get("code").asText()).isEqualTo("ECUE2"));
        String keitas = jetonDe("keita.planning");
        assertThat(lire(keitas, get(API + "/evaluations/cours/" + annee + "/" + ec)).at("/cours/etudiants").asInt()).isEqualTo(1);
        placer(seance(cm, keita, grande, PASSE, 8, 10));
        publier();
        assertThat(mesSeances(awa)).isEmpty();
        String seance = seances().get(0).get("id").asText();
        assertThat(lire(scolarite, get(API + "/presences/seances/" + seance)).toString()).contains("P-0002").doesNotContain("P-0001");

        // Elle compte dans les moyennes et les crédits.
        JsonNode resultats = lire(responsable, get(API + "/evaluations/resultats?annee=" + annee + "&formation=" + formation + "&semestre=1")).get("etudiants");
        JsonNode sienne = resultats.get(0).get("matricule").asText().equals("P-0001") ? resultats.get(0) : resultats.get(1);
        assertThat(sienne.at("/session1/creditsAcquis").asInt()).isEqualTo(15);
        assertThat(sienne.at("/session1/ues/0/etat").asText()).isEqualTo("RECONNUE");
        assertThat(sienne.at("/session1/ues/0/moyenne").decimalValue()).isEqualByComparingTo("12.50");

        appeler(scolarite, delete(API + "/equivalences/" + inscriptionAwa + "/" + decision), null).andExpect(status().isForbidden());
        appeler(responsable, delete(API + "/equivalences/" + bah + "/" + decision), null).andExpect(status().isNotFound());
        assertThat(lireCorps(appeler(responsable, delete(API + "/equivalences/" + inscriptionAwa + "/" + decision), null).andExpect(status().isOk())).get("equivalences")).isEmpty();
        assertThat(lire(awa, get(API + "/mes-cours"))).hasSize(2);
    }

    @Test
    void uneUeJugeeNeSeReconnaitPlusEtLeProcesVerbalLaProtege() throws Exception {
        String decision = lireCorps(reconnaitre(responsable, inscriptionAwa, null, ue1).andExpect(status().isCreated())).at("/equivalences/0/id").asText();
        UUID jury = juger("RATTRAPAGE", "RECONNUE", "NON_VALIDEE");
        assertThat(message(reconnaitre(responsable, inscriptionAwa, null, ue2))).contains("déjà jugée");
        assertThat(message(appeler(responsable, delete(API + "/equivalences/" + inscriptionAwa + "/" + decision), null))).contains("signé");
        jdbc.update("UPDATE univ_jury SET statut = 'PREPARE' WHERE id = ?", jury);
        assertThat(message(appeler(responsable, delete(API + "/equivalences/" + inscriptionAwa + "/" + decision), null))).contains("UE1");
        jdbc.update("UPDATE univ_pv SET en_vigueur = false");
        appeler(responsable, delete(API + "/equivalences/" + inscriptionAwa + "/" + decision), null).andExpect(status().isOk());
    }

    @Test
    void lesCreditsReconnusComptentPourLeDiplome() throws Exception {
        reconnaitre(responsable, inscriptionAwa, "14", ue1, ue2).andExpect(status().isCreated());
        jdbc.update("UPDATE univ_formation SET nombre_semestres = 2 WHERE id = ?", formation);
        JsonNode semestre = lire(scolarite, get(API + "/diplomes/candidats?annee=" + annee + "&formation=" + formation)).at("/candidats/0/semestres/0");
        assertThat(semestre.get("credits").asInt()).isEqualTo(30);
        assertThat(semestre.get("moyenne").decimalValue()).isEqualByComparingTo("14");
        assertThat(semestre.get("blocage").isNull()).isTrue();
        assertThat(semestre.toString()).contains("Équivalence : D-12");
    }

    @Test
    void unRedoublantGardeSesUeAcquises() throws Exception {
        juger("AJOURNE", "VALIDEE", "NON_VALIDEE");
        String id = reinscrire(anneeSuivante(), 1);
        JsonNode e = lire(scolarite, get(API + "/inscriptions/" + id + "/equivalences"));
        assertThat(e.get("equivalences")).hasSize(1);
        assertThat(e.at("/equivalences/0/nature").asText()).isEqualTo("JURY");
        assertThat(e.at("/equivalences/0/reference").asText()).isEqualTo("PV-1");
        assertThat(e.at("/equivalences/0/ues")).singleElement().satisfies(u -> assertThat(u.get("code").asText()).isEqualTo("UE1"));
        assertThat(e.get("credits").asInt()).isZero();
        assertThat(suivie(id, ue1).get("reconnue").asBoolean()).isTrue();
        assertThat(suivie(id, ue2).get("reconnue").asBoolean()).isFalse();
        // L'année jugée ne change pas.
        assertThat(lire(scolarite, get(equivalences())).get("equivalences")).isEmpty();
        // Il peut quand même choisir de la repasser.
        String chemin = API + "/equivalences/" + id + "/" + e.at("/equivalences/0/id").asText() + "/" + e.at("/equivalences/0/ues/0/id").asText();
        assertThat(lireCorps(appeler(responsable, delete(chemin), null).andExpect(status().isOk())).get("equivalences")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_equivalence", Integer.class)).isZero();
    }

    // --- Programme détaillé ---

    @Test
    void chacunEcritEtLitLesProgrammesQuiLeConcernent() throws Exception {
        String keitas = jetonDe("keita.planning");
        String awa = jetonDe("awa.planning");
        JsonNode vide = lire(awa, get(API + "/syllabus/" + ec));
        assertThat(vide.get("modifieLe").isNull()).isTrue();
        assertThat(vide.get("poidsExamen").asInt()).isEqualTo(60);
        assertThat(vide.get("modifiable").asBoolean()).isFalse();
        assertThat(lire(keitas, get(API + "/syllabus/" + ec)).get("modifiable").asBoolean()).isTrue();

        // La maquette est validée : le programme s'écrit quand même. Keita n'écrit pas celui de l'UE2.
        programmer(keitas, ec.toString(), "Comprendre la récursivité\n\nÉcrire un tri").andExpect(status().isOk());
        programmer(keitas, ecDe(ue2), "Analyse").andExpect(status().isForbidden());
        programmer(scolarite, ec.toString(), "x").andExpect(status().isForbidden());
        programmer(awa, ec.toString(), "x").andExpect(status().isForbidden());
        assertThat(lire(awa, get(API + "/syllabus/" + ec)).get("objectifs").asText()).contains("récursivité");
        assertThat(pdf(awa, "/syllabus/" + ec + "/pdf")).contains("Comprendre la récursivité").contains("contrôle continu 40 %");
        assertThat(pdf(scolarite, "/maquettes/" + maquette + "/syllabus")).contains("Écrire un tri").contains("Analyse").contains("pas encore rédigé");
        appeler(awa, get(API + "/maquettes/" + maquette + "/syllabus"), null).andExpect(status().isForbidden());

        // Un étudiant d'une autre formation ne le voit pas ; vidé, le programme disparaît.
        jdbc.update("UPDATE univ_inscription SET statut = 'ANNULEE' WHERE id = ?", inscriptionAwa);
        appeler(awa, get(API + "/syllabus/" + ec), null).andExpect(status().isNotFound());
        programmer(responsable, ec.toString(), "  ").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_syllabus", Integer.class)).isZero();
    }

    // --- Aides ---

    private UUID ue(UUID ec) {
        return jdbc.queryForObject("SELECT ue_id FROM univ_ec WHERE id = ?", UUID.class, ec);
    }

    private String ecDe(UUID ue) {
        return jdbc.queryForObject("SELECT id::text FROM univ_ec WHERE ue_id = ?", String.class, ue);
    }

    private static Map<String, Object> avecPrerequis(String code, int semestre, String... requis) {
        Map<String, Object> dto = ue(code, 15, "FONDAMENTALE", null);
        dto.put("semestre", semestre);
        dto.put("prerequis", List.of(requis));
        return dto;
    }

    /** UE du semestre 3 qui demande celle-ci. */
    private UUID ue3(String requise) {
        UUID ue = ue(ec(maquette, "UE3", "Algorithmique avancée", null));
        jdbc.update("UPDATE univ_ue SET semestre = 3 WHERE id = ?", ue);
        jdbc.update("INSERT INTO univ_prerequis (ue_id, requis_id) SELECT ?, id FROM univ_ue WHERE maquette_id = ? AND code = ?", ue, maquette, requise);
        return ue;
    }

    private UUID anneeSuivante() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO annee_scolaire (id, etablissement_id, libelle, date_debut, date_fin, statut) VALUES (?, ?, ?, ?, ?, 'ACTIVE')", id, UNIVERSITE,
                (JOUR.getYear() + 1) + "-" + (JOUR.getYear() + 2), JOUR.plusDays(280), JOUR.plusDays(600));
        jdbc.update("INSERT INTO univ_annee (annee_id, etablissement_id, etat) VALUES (?, ?, 'OUVERTE')", id, UNIVERSITE);
        for (int niveau : List.of(1, 2)) {
            jdbc.update("INSERT INTO univ_tarif (etablissement_id, annee_id, formation_id, niveau, montant, minimum) VALUES (?, ?, ?, ?, 0, 0)", UNIVERSITE, id, formation, niveau);
        }
        return id;
    }

    private String reinscrire(UUID annee, int niveau) throws Exception {
        return creer(scolarite, "/inscriptions", Map.of("matricule", "P-0001", "anneeId", annee, "formationId", formation, "niveau", niveau, "justification", "PV du jury", "equivalence", false))
                .get("id").asText();
    }

    private JsonNode suivie(String inscription, UUID ue) throws Exception {
        for (JsonNode s : lire(scolarite, get(API + "/inscriptions/" + inscription)).get("semestres")) {
            for (JsonNode u : s.get("ues")) {
                if (u.get("ueId").asText().equals(ue.toString())) {
                    return u;
                }
            }
        }
        throw new AssertionError("UE absente");
    }

    /** Procès-verbal signé du semestre 1 pour Awa. Rend le jury. */
    private UUID juger(String decision, String etat1, String etat2) {
        UUID jury = UUID.randomUUID();
        UUID pv = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) VALUES (?, ?, ?, ?, 1, 1, 'SIGNE', ?)", jury, UNIVERSITE, annee, formation, compteKeita);
        jdbc.update("INSERT INTO univ_pv (id, etablissement_id, jury_id, version, numero, entete, signe_le, en_vigueur, publication_le) VALUES (?, ?, ?, 1, 'PV-1', '{}', now(), true, now() - interval '1 minute')",
                pv, UNIVERSITE, jury);
        String ue = "{\"ueId\":\"%s\",\"code\":\"%s\",\"intitule\":\"%s\",\"credits\":15,\"moyenne\":11,\"etat\":\"%s\",\"ecs\":[]}";
        jdbc.update("INSERT INTO univ_pv_ligne (etablissement_id, pv_id, inscription_id, eleve_id, decision, detail) SELECT ?, ?, id, eleve_id, ?, ? FROM univ_inscription WHERE id = ?", UNIVERSITE, pv, decision, """
                {"inscriptionId":"%s","matricule":"P-0001","nom":"Diallo","prenom":"Awa","points":[],"manquants":15,"proposee":"%s","decision":"%s","motif":null,
                 "resultat":{"moyenne":10,"creditsAcquis":15,"credits":30,"complet":true,"ues":[%s,%s]}}"""
                .formatted(inscriptionAwa, decision, decision, ue.formatted(ue1, "UE1", "Algorithmique", etat1), ue.formatted(ue2, "UE2", "Analyse", etat2)), inscriptionAwa);
        return jury;
    }

    private String equivalences() {
        return API + "/inscriptions/" + inscriptionAwa + "/equivalences";
    }

    private ResultActions reconnaitre(String jeton, UUID inscription, String moyenne, UUID... ues) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("inscriptionId", inscription, "origine", "Université de Sikasso, L1", "reference", "D-12", "decideeLe", JOUR.toString()));
        dto.put("ues", List.of(ues).stream().map(ue -> {
            Map<String, Object> ligne = new HashMap<>(Map.of("ueId", ue));
            ligne.put("moyenne", moyenne);
            return ligne;
        }).toList());
        MockMultipartHttpServletRequestBuilder requete = multipart(API + "/equivalences");
        requete.file(new MockMultipartFile("decision", "", "application/json", objectMapper.writeValueAsBytes(dto)));
        requete.file(new MockMultipartFile("fichier", "décision.pdf", "application/pdf", PDF));
        return appeler(jeton, requete, null);
    }

    private ResultActions programmer(String jeton, String ec, String objectifs) throws Exception {
        return appeler(jeton, put(API + "/syllabus/" + ec), Map.of("objectifs", objectifs));
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }

    private String pdf(String jeton, String chemin) throws Exception {
        try (PDDocument document = PDDocument.load(appeler(jeton, get(API + chemin), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
