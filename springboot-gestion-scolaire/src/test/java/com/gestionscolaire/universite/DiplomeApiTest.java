package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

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

/** Attestations, diplômes, suppléments, registre et vérification publique (EF-DIP-02 à 09, PR-18). */
class DiplomeApiTest extends PlanningTestBase {

    private static final String DIPLOMES = API + "/diplomes";
    private UUID pv;
    private UUID jury;

    /** Formation de deux semestres de 15 crédits. Awa a acquis le premier avec 14 ; le second n'est pas jugé dans DoniSo. */
    @BeforeEach
    void preparerDiplome() {
        jdbc.update("UPDATE univ_formation SET nombre_semestres = 2, specialite = NULL WHERE id = ?", formation);
        jdbc.update("UPDATE univ_maquette SET credits_par_semestre = 15 WHERE id = ?", maquette);
        jury = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, statut, president_id) VALUES (?, ?, ?, ?, 1, 1, 'SIGNE', ?)",
                jury, UNIVERSITE, annee, formation, compteKeita);
        pv = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_pv (id, etablissement_id, jury_id, version, numero, entete, signe_le, en_vigueur, publication_le) VALUES (?, ?, ?, 1, 'PV-1', '{}', now(), true, now() - interval '1 minute')",
                pv, UNIVERSITE, jury);
        juger("VALIDE", "VALIDEE", "14.00");
    }

    @Test
    void lesPointsBloquantsSontListesPuisLeves() throws Exception {
        modele("ATTESTATION");
        JsonNode awa = awa();
        assertThat(awa.get("bloquants").toString()).contains("Semestre 2 : aucun résultat publié").contains("lieu de naissance").contains("50 000 FCFA").contains("Bibliothèque");
        assertThat(awa.at("/semestres/0/blocage").isNull()).isTrue();
        assertThat(message(editer("ATTESTATION"))).contains("Awa Diallo").contains("Semestre 2");

        // Un semestre jugé ici ne se reconnaît pas ; la scolarité ne reconnaît rien.
        assertThat(message(reconnaitre(responsable, 1))).contains("déjà acquis");
        reconnaitre(scolarite, 2).andExpect(status().isForbidden());
        completer();
        awa = awa();
        assertThat(awa.get("bloquants")).isEmpty();
        assertThat(awa.get("credits").asInt()).isEqualTo(30);
        assertThat(awa.get("moyenne").decimalValue()).isEqualByComparingTo("13.00");
        assertThat(awa.get("mention").asText()).isEqualTo("Assez bien");

        String texte = pdf(editer("ATTESTATION"));
        assertThat(texte).contains("Awa Diallo").contains("née le 06/05/2004 à Ségou").contains("Mention : Assez bien").contains("Pr Sangaré").doesNotContain("Spécialité").doesNotContain("{");
        // Le quitus et la reconnaissance ne se retirent plus sous un document valable.
        assertThat(message(quitus(false))).contains("AR-");
        assertThat(message(appeler(responsable, delete(DIPLOMES + "/semestres-reconnus/" + awa.at("/semestres/1/reconnuId").asText()), null))).contains("AR-");
    }

    @Test
    void unEchecNeSeContournePas() throws Exception {
        jdbc.update("DELETE FROM univ_pv_ligne");
        juger("RATTRAPAGE", "NON_VALIDEE", "8.00");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : 15 crédits manquent (UE1)");
        assertThat(message(reconnaitre(responsable, 1))).contains("jugé dans DoniSo");
        jdbc.update("DELETE FROM univ_pv_ligne");
        juger("AJOURNE", "VALIDEE", "14.00");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : le jury a décidé « Ajourné »");
        // Rien ne compte avant la publication.
        jdbc.update("UPDATE univ_pv SET publication_le = NULL");
        assertThat(awa().get("bloquants").toString()).contains("Semestre 1 : aucun résultat publié");
    }

    @Test
    void leModeleSeValideAvantTouteEdition() throws Exception {
        completer();
        assertThat(message(editer("DIPLOME"))).contains("direction");
        Map<String, Object> modele = saisieModele("DIPLOME");
        appeler(scolarite, put(DIPLOMES + "/modeles"), modele).andExpect(status().isForbidden());
        modele.put("corps", "Décerné à {nom}, {prenon}, {diplome}");
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("{prenon}");
        modele.put("corps", "Vu les textes\n# {prenom} {nom}\n{specialite}\nest titulaire de : {diplome}");
        modele.put("secondSignataire", "Dr Traoré");
        assertThat(message(appeler(direction, put(DIPLOMES + "/modeles"), modele))).contains("second signataire");
        modele.put("secondeFonction", "Doyen");
        assertThat(pdf(appeler(direction, post(DIPLOMES + "/modeles/apercu"), modele))).contains("SPÉCIMEN").contains("Dr Traoré");
        assertThat(compter()).isZero();
        appeler(direction, put(DIPLOMES + "/modeles"), modele).andExpect(status().isOk());
        assertThat(pdf(editer("DIPLOME"))).contains("est titulaire de : Licence").contains("DI-");
    }

    @Test
    void lesNumerosSeSuiventEtUnLotSeReimprime() throws Exception {
        completer();
        modele("DIPLOME");
        modele("SUPPLEMENT");
        assertThat(message(editer("SUPPLEMENT"))).contains("compétences");
        appeler(responsable, put(DIPLOMES + "/formations/" + formation + "/competences"), Map.of("competences", "Écrire un programme.")).andExpect(status().isNoContent());
        assertThat(message(editer("SUPPLEMENT"))).contains("avant son supplément");
        String premier = pdf(editer("DIPLOME"));
        editer("DIPLOME").andExpect(status().isOk());
        assertThat(compter()).isEqualTo(1);
        JsonNode d = registre("DIPLOME").at("/documents/0");
        assertThat(premier).contains(d.get("numero").asText());
        assertThat(d.get("numero").asText()).endsWith("-00001");
        assertThat(pdf(editer("SUPPLEMENT"))).contains("Écrire un programme.").contains("Reconnu : Relevé 12/2024").contains("Algorithmique").contains("année d'études 1");
        assertThat(pdf(appeler(scolarite, post(DIPLOMES + "/documents/imprimer"), Map.of("documentIds", List.of(d.get("id").asText()))))).contains(d.get("numero").asText());

        // Le procès-verbal ne se rouvre plus sous un diplôme.
        assertThat(message(appeler(direction, post(API + "/jurys/" + jury + "/rouvrir"), Map.of("motif", "Erreur")))).contains(d.get("numero").asText());
        appeler(direction, post(DIPLOMES + "/documents/" + d.get("id").asText() + "/annuler"), Map.of("motif", "Erreur de nom")).andExpect(status().isOk());
        assertThat(registre("SUPPLEMENT").at("/documents/0/etat").asText()).isEqualTo("ANNULE");
        appeler(direction, post(API + "/jurys/" + jury + "/rouvrir"), Map.of("motif", "Erreur")).andExpect(status().isOk());
    }

    @Test
    void remiseDuplicataEtVerification() throws Exception {
        completer();
        modele("DIPLOME");
        editer("DIPLOME").andExpect(status().isOk());
        JsonNode d = registre("DIPLOME").at("/documents/0");
        String id = d.get("id").asText();
        String numero = d.get("numero").asText();
        assertThat(message(remettre(id, JOUR.minusDays(3).toString()))).contains("date de remise");
        JsonNode remis = lireCorps(remettre(id, JOUR.toString()).andExpect(status().isOk()));
        assertThat(remis.get("remisA").asText()).isEqualTo("Awa Diallo");
        assertThat(lire(jetonDe("awa.planning"), get(API + "/mes-documents")).at("/0/numero").asText()).isEqualTo(numero);
        appeler(jetonDe("awa.planning"), get(DIPLOMES + "/registre?type=DIPLOME&annee=2026"), null).andExpect(status().isForbidden());

        String code = jdbc.queryForObject("SELECT code FROM univ_document_officiel", String.class);
        JsonNode vu = lireCorps(appeler(null, get("/api/public/documents/" + code.toLowerCase()), null).andExpect(status().isOk()));
        assertThat(vu.get("etat").asText()).isEqualTo("VALIDE");
        assertThat(vu.toString()).doesNotContain("moyenne").doesNotContain("mention").doesNotContain("2004");
        parNumero(numero, "DIALLO").andExpect(status().isOk());
        parNumero("DI-2026-99999", "Diallo").andExpect(status().isNotFound());

        appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isForbidden());
        JsonNode duplicata = lireCorps(appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/dupliquer"), Map.of("motif", "Perte déclarée")).andExpect(status().isOk()));
        assertThat(duplicata.get("remplace").asText()).isEqualTo(numero);
        assertThat(duplicata.get("numero").asText()).endsWith("-00002");
        assertThat(pdf(appeler(scolarite, post(DIPLOMES + "/documents/imprimer"), Map.of("documentIds", List.of(duplicata.get("id").asText()))))).contains("DUPLICATA").contains(numero);
        assertThat(lireCorps(parNumero(numero, "Diallo")).get("etat").asText()).isEqualTo("REMPLACE");
        assertThat(message(remettre(id, JOUR.toString()))).contains("plus valable");

        // Deviner un nom à partir d'un numéro : les essais sont comptés.
        for (int i = 0; i < 10; i++) {
            parNumero(numero, "Nom" + i).andExpect(status().isNotFound());
        }
        assertThat(message(parNumero(numero, "Diallo"))).contains("Trop d'essais");
    }

    @Test
    void laSortiePourDiplomeExigeLeRegistre() throws Exception {
        completer();
        UUID eleve = jdbc.queryForObject("SELECT eleve_id FROM univ_inscription WHERE id = ?", UUID.class, inscriptionAwa);
        Map<String, Object> sortie = Map.of("eleveId", eleve, "type", "SORTIE", "motif", "DIPLOME", "dateEffet", JOUR.toString(), "decision", "Fin d'études");
        assertThat(message(appeler(scolarite, post(API + "/departs"), sortie))).contains("registre");
        modele("DIPLOME");
        editer("DIPLOME").andExpect(status().isOk());
        appeler(scolarite, post(API + "/departs"), sortie).andExpect(status().is2xxSuccessful());
    }

    // --- Aides ---

    private void juger(String decision, String etat, String moyenne) {
        String ue = jdbc.queryForObject("SELECT ue_id::text FROM univ_ec WHERE id = ?", String.class, ec);
        jdbc.update("INSERT INTO univ_pv_ligne (etablissement_id, pv_id, inscription_id, eleve_id, decision, detail) SELECT ?, ?, id, eleve_id, ?, ? FROM univ_inscription WHERE id = ?",
                UNIVERSITE, pv, decision, """
                        {"inscriptionId":"%s","matricule":"P-0001","nom":"Diallo","prenom":"Awa","points":[],"manquants":0,"proposee":"%s","decision":"%s","motif":null,
                         "resultat":{"moyenne":%s,"creditsAcquis":%d,"credits":15,"complet":true,"ues":[{"ueId":"%s","code":"UE1","intitule":"Algorithmique","credits":15,"moyenne":%s,"etat":"%s","ecs":[]}]}}"""
                        .formatted(inscriptionAwa, decision, decision, moyenne, "VALIDEE".equals(etat) ? 15 : 0, ue, moyenne, etat), inscriptionAwa);
    }

    /** Lève tout ce qui bloque le dossier d'Awa. */
    private void completer() throws Exception {
        jdbc.update("UPDATE eleve SET lieu_naissance = 'Ségou' WHERE matricule = 'P-0001'");
        jdbc.update("UPDATE univ_inscription SET montant = 0, minimum = 0 WHERE id = ?", inscriptionAwa);
        reconnaitre(responsable, 2).andExpect(status().isNoContent());
        quitus(true).andExpect(status().isNoContent());
    }

    private ResultActions reconnaitre(String jeton, int semestre) throws Exception {
        return appeler(jeton, post(DIPLOMES + "/semestres-reconnus"), Map.of("inscriptionIds", List.of(inscriptionAwa), "semestres", List.of(semestre), "reference", "Relevé 12/2024", "moyenne", 12));
    }

    private ResultActions quitus(boolean donne) throws Exception {
        return appeler(scolarite, put(DIPLOMES + "/quitus"), Map.of("inscriptionIds", List.of(inscriptionAwa), "service", "Bibliothèque", "donne", donne));
    }

    private JsonNode awa() throws Exception {
        return lire(scolarite, get(DIPLOMES + "/candidats?annee=" + annee + "&formation=" + formation)).at("/candidats/0");
    }

    private Map<String, Object> saisieModele(String type) throws Exception {
        for (JsonNode m : lire(direction, get(DIPLOMES + "/parametres")).get("modeles")) {
            if (m.get("type").asText().equals(type)) {
                Map<String, Object> saisie = new HashMap<>(objectMapper.convertValue(m, Map.class));
                saisie.put("signataire", "Pr Sangaré");
                saisie.put("fonction", "Recteur");
                return saisie;
            }
        }
        throw new AssertionError(type);
    }

    private void modele(String type) throws Exception {
        appeler(direction, put(DIPLOMES + "/modeles"), saisieModele(type)).andExpect(status().isOk());
    }

    private ResultActions editer(String type) throws Exception {
        return appeler(scolarite, post(DIPLOMES + "/documents"), Map.of("type", type, "inscriptionIds", List.of(inscriptionAwa)));
    }

    private JsonNode registre(String type) throws Exception {
        return lire(scolarite, get(DIPLOMES + "/registre?type=" + type + "&annee=" + JOUR.getYear()));
    }

    private ResultActions remettre(String id, String le) throws Exception {
        return appeler(scolarite, post(DIPLOMES + "/documents/" + id + "/remettre"), Map.of("le", le, "a", "Awa Diallo"));
    }

    private ResultActions parNumero(String numero, String nom) throws Exception {
        return appeler(null, get("/api/public/documents/universites/" + UNIVERSITE + "/" + numero + "?nom=" + nom), null);
    }

    private int compter() {
        return jdbc.queryForObject("SELECT count(*) FROM univ_document_officiel", Integer.class);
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
