package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.universite.service.RelanceAutomatique;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.ArrayList;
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

/** Demandes et réclamations des étudiants (EF-REC-01 à 06, PR-21). */
class DemandeApiTest extends PlanningTestBase {

    private static final String DEMANDES = API + "/demandes";
    private static final String MIENNES = API + "/mes-demandes";
    private static final MockMultipartFile PDF = new MockMultipartFile("fichier", "piece.pdf", "application/pdf", "%PDF-1.4 test".getBytes());

    @Autowired
    private RelanceAutomatique taches;
    private String awa;
    private String enseignant;

    @BeforeEach
    void preparerDemandes() throws Exception {
        awa = jetonDe("awa.planning");
        enseignant = jetonDe("keita.planning");
    }

    @Test
    void uneAttestationPorteUnNumeroEtUnDelaiPuisArriveEnLigne() throws Exception {
        JsonNode d = deposee(deposer("Attestation d'inscription", Map.of(), null));
        assertThat(d.get("numero").asText()).startsWith("DEM-").endsWith("-00001");
        assertThat(d.get("echeance").asText()).isEqualTo(JOUR.plusDays(3).toString());
        assertThat(d.get("statut").asText()).isEqualTo("RECUE");
        assertThat(d.get("aTraiter").asBoolean()).isFalse();
        assertThat(titres(compteAwa)).containsExactly("Demande reçue");
        assertThat(message(deposer("Attestation d'inscription", Map.of(), null))).contains("encore en cours");

        String id = d.get("id").asText();
        JsonNode vue = lire(scolarite, get(DEMANDES)).get(0);
        assertThat(vue.get("aTraiter").asBoolean()).isTrue();
        assertThat(vue.get("aDecider").asBoolean()).isTrue();
        assertThat(vue.get("formation").asText()).contains("Licence LINFO");
        assertThat(lire(direction, get(DEMANDES)).get(0).get("aTraiter").asBoolean()).isFalse();
        assertThat(message(appeler(direction, post(DEMANDES + "/" + id + "/prendre"), null))).contains("la scolarité");
        assertThat(lireCorps(appeler(scolarite, post(DEMANDES + "/" + id + "/prendre"), null).andExpect(status().isOk())).get("statut").asText()).isEqualTo("EN_COURS");
        appeler(scolarite, post(DEMANDES + "/" + id + "/prendre"), null).andExpect(status().isConflict());
        assertThat(message(decider(scolarite, id, false, null, null))).contains("refus");
        decider(scolarite, id, true, "Bonne année", PDF).andExpect(status().isOk());
        assertThat(message(decider(scolarite, id, true, null, null))).contains("déjà traitée");

        JsonNode mienne = lire(awa, get(MIENNES)).at("/demandes/0");
        assertThat(mienne.get("statut").asText()).isEqualTo("ACCEPTEE");
        assertThat(mienne.get("nomReponse").asText()).isEqualTo("piece.pdf");
        assertThat(mienne.get("closePar").isNull()).isTrue();
        appeler(awa, get(MIENNES + "/" + id + "/reponse"), null).andExpect(status().isOk());
        appeler(awa, get(MIENNES + "/" + id + "/fichier"), null).andExpect(status().isConflict());
        assertThat(titres(compteAwa)).containsExactly("Demande reçue", "Demande en cours", "Demande acceptée");
        // Une demande close n'empêche pas la suivante.
        assertThat(deposee(deposer("Attestation d'inscription", Map.of(), null)).get("numero").asText()).endsWith("-00002");
    }

    @Test
    void uneNoteSeContesteDansLeDelaiEtPasseParLEnseignant() throws Exception {
        UUID pv = pvPublie(0);
        assertThat(lire(awa, get(MIENNES)).at("/resultats/0/notes/0/intitule").asText()).isEqualTo("Algorithmique");
        assertThat(message(deposer("Contestation d'une note", Map.of(), null))).contains("Choisissez la note");
        Map<String, String> note = Map.of("pvId", pv.toString(), "ecId", ec.toString());
        JsonNode d = deposee(deposer("Contestation d'une note", note, null));
        assertThat(d.get("cible").asText()).contains("Algorithmique : 9,50").contains("semestre 1, première session");
        assertThat(d.get("etapes")).hasSize(2);
        assertThat(message(deposer("Contestation d'une note", note, null))).contains("déjà contesté");
        assertThat(titres(compteKeita)).containsExactly("Avis attendu sur une demande");

        String id = d.get("id").asText();
        assertThat(lire(enseignant, get(DEMANDES)).get(0).get("aTraiter").asBoolean()).isTrue();
        assertThat(message(avis(responsable, id, true, null))).contains("l'enseignant du cours");
        assertThat(message(decider(enseignant, id, true, null, null))).contains("donnez votre avis");
        assertThat(message(avis(enseignant, id, false, " "))).contains("défavorable");
        avis(enseignant, id, false, "Copie bien corrigée").andExpect(status().isOk());

        JsonNode mienne = lire(awa, get(MIENNES)).at("/demandes/0");
        assertThat(mienne.at("/etapes/0/faite").asBoolean()).isTrue();
        assertThat(mienne.at("/etapes/1/enCours").asBoolean()).isTrue();
        assertThat(mienne.toString()).doesNotContain("Copie bien corrigée").doesNotContain("Keita");
        assertThat(lire(responsable, get(DEMANDES)).get(0).at("/etapes/0/commentaire").asText()).isEqualTo("Copie bien corrigée");
        decider(responsable, id, true, "Une question n'a pas été comptée", null).andExpect(status().isOk());
        assertThat(titres(compteKeita)).contains("Contestation acceptée");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_interne WHERE lien_cible = ?", Integer.class, "/ecole/evaluations/" + annee + "/" + ec)).isEqualTo(1);
    }

    @Test
    void apresLeDelaiLaContestationEstFermee() throws Exception {
        UUID pv = pvPublie(15);
        assertThat(lire(awa, get(MIENNES)).at("/resultats/0/ouverte").asBoolean()).isTrue();
        jdbc.update("UPDATE univ_pv SET publication_le = publication_le - interval '1 day'");
        assertThat(lire(awa, get(MIENNES)).at("/resultats/0/ouverte").asBoolean()).isFalse();
        Map<String, String> note = Map.of("pvId", pv.toString(), "ecId", ec.toString());
        assertThat(message(deposer("Contestation d'une note", note, null))).contains("délai").contains("passé");
        // Chaque université fixe son délai.
        Map<String, Object> reglage = reglage();
        reglage.put("contestationJours", 20);
        appeler(direction, put(DEMANDES + "/reglage"), reglage).andExpect(status().isOk());
        deposer("Contestation d'une note", note, null).andExpect(status().isCreated());
    }

    @Test
    void sansEnseignantConnecteLaContestationVaAuResponsable() throws Exception {
        UUID pv = pvPublie(0);
        jdbc.update("UPDATE enseignant SET utilisateur_id = NULL WHERE id = ?", keita);
        JsonNode d = deposee(deposer("Contestation d'une note", Map.of("pvId", pv.toString(), "ecId", ec.toString()), null));
        assertThat(d.get("etapes")).hasSize(1);
        assertThat(d.at("/etapes/0/service").asText()).isEqualTo("PEDAGOGIE");
        assertThat(lire(enseignant, get(DEMANDES))).isEmpty();
        appeler(enseignant, get(DEMANDES + "/" + d.get("id").asText() + "/fichier"), null).andExpect(status().isNotFound());
    }

    @Test
    void lesServicesRepondentDansLOrdre() throws Exception {
        assertThat(message(deposer("Changement de filière", Map.of("formationId", formation.toString()), null))).contains("Choisissez la formation");
        String unite = jdbc.queryForObject("SELECT unite_id::text FROM univ_formation WHERE id = ?", String.class, formation);
        String gestion = creer(scolarite, "/formations", formationDto(unite, "LGEST", 6)).get("id").asText();
        assertThat(lire(awa, get(MIENNES)).get("formations")).hasSize(1);
        String id = deposee(deposer("Changement de filière", Map.of("formationId", gestion), null)).get("id").asText();
        assertThat(message(avis(scolarite, id, true, null))).contains("responsable pédagogique");
        avis(responsable, id, true, null).andExpect(status().isOk());
        assertThat(message(decider(direction, id, true, null, null))).contains("la scolarité");
        avis(scolarite, id, true, "Dossier complet").andExpect(status().isOk());
        assertThat(message(avis(direction, id, true, null))).contains("décide");
        decider(direction, id, true, null, null).andExpect(status().isOk());
        assertThat(titres(compte("scol.univc"))).contains("Changement de filière accepté");
    }

    @Test
    void unTransfertSeRetireTantQuilNEstPasDecide() throws Exception {
        assertThat(message(deposer("Transfert vers un autre établissement", Map.of(), null))).contains("où vous voulez aller");
        Map<String, String> accueil = Map.of("etablissementAccueil", "Université de Ségou");
        String id = deposee(deposer("Transfert vers un autre établissement", accueil, null)).get("id").asText();
        assertThat(lire(awa, get(MIENNES)).toString()).doesNotContain("Lycée");
        avis(scolarite, id, true, null).andExpect(status().isOk());
        appeler(scolarite, post(MIENNES + "/" + id + "/retirer"), null).andExpect(status().isForbidden());
        assertThat(lireCorps(appeler(awa, post(MIENNES + "/" + id + "/retirer"), null).andExpect(status().isOk())).get("statut").asText()).isEqualTo("RETIREE");
        assertThat(message(appeler(awa, post(MIENNES + "/" + id + "/retirer"), null))).contains("retirée");
        assertThat(message(decider(direction, id, true, null, null))).contains("retirée");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_audit WHERE action = 'RETRAIT_DEMANDE' AND id_entite = ?::uuid", Integer.class, id)).isEqualTo(1);
        assertThat(titres(compteAwa)).endsWith("Demande retirée");

        String second = deposee(deposer("Transfert vers un autre établissement", accueil, null)).get("id").asText();
        avis(scolarite, second, true, null).andExpect(status().isOk());
        decider(direction, second, true, null, null).andExpect(status().isOk());
        assertThat(message(appeler(awa, post(MIENNES + "/" + second + "/retirer"), null))).contains("déjà traitée");
    }

    @Test
    void uneDemandeSansReponseRemonteAuResponsable() throws Exception {
        String id = deposee(deposer("Relevé de notes", Map.of(), null)).get("id").asText();
        taches.remonter();
        assertThat(message(decider(direction, id, true, null, null))).contains("la scolarité");
        jdbc.update("UPDATE univ_demande SET etape_depuis = now() - interval '6 days'");
        for (int i = 0; i < 2; i++) {
            taches.remonter();
        }
        assertThat(titres(compte("admin.univc"))).containsOnlyOnce("Demande sans réponse");
        assertThat(lire(direction, get(DEMANDES)).at("/0/remontee").asBoolean()).isTrue();
        assertThat(lire(awa, get(MIENNES)).at("/demandes/0/remontee").asBoolean()).isFalse();
        decider(direction, id, true, null, null).andExpect(status().isOk());
    }

    @Test
    void leDocumentExigeEtLesFormatsSontControles() throws Exception {
        assertThat(message(deposer("Duplicata d'un document", Map.of(), null))).contains("Déclaration de perte");
        assertThat(message(deposer("Duplicata d'un document", Map.of(), new MockMultipartFile("fichier", "a.exe", "application/x-msdownload", new byte[]{1})))).contains("Format");
        String id = deposee(deposer("Duplicata d'un document", Map.of(), PDF)).get("id").asText();
        appeler(scolarite, get(DEMANDES + "/" + id + "/fichier"), null).andExpect(status().isOk());
        appeler(jetonDe("admin.lyceeb"), get(DEMANDES + "/" + id + "/fichier"), null).andExpect(r -> assertThat(r.getResponse().getStatus()).isIn(403, 404, 409));
        // Un autre étudiant n'y accède pas.
        UUID autre = compteKeita;
        jdbc.update("UPDATE utilisateur SET role = 'ELEVE' WHERE id = ?", autre);
        etudiant("P-0002", "Bah", "Issa", autre);
        String bah = jetonDe("keita.planning");
        assertThat(lire(bah, get(MIENNES)).get("demandes")).isEmpty();
        appeler(bah, get(MIENNES + "/" + id + "/fichier"), null).andExpect(status().isNotFound());
        appeler(bah, post(MIENNES + "/" + id + "/retirer"), null).andExpect(status().isNotFound());
        appeler(bah, get(DEMANDES), null).andExpect(status().isForbidden());
    }

    @Test
    void chaqueUniversiteRegleSesDemandes() throws Exception {
        Map<String, Object> reglage = reglage();
        appeler(scolarite, put(DEMANDES + "/reglage"), reglage).andExpect(status().isForbidden());
        List<Map<String, Object>> types = types(reglage);
        assertThat(types).hasSize(8);
        assertThat(types.get(7).get("intitule").toString()).startsWith("Mes données personnelles");
        deposer("Relevé de notes", Map.of(), null).andExpect(status().isCreated());

        Map<String, Object> releve = types.get(2);
        types.remove(releve);
        assertThat(message(appeler(direction, put(DEMANDES + "/reglage"), reglage))).contains("fermez-la");
        releve.put("actif", false);
        types.add(releve);
        types.remove(0);
        types.add(type("Changement de groupe", "SIMPLE", List.of("PEDAGOGIE")));
        JsonNode apres = lireCorps(appeler(direction, put(DEMANDES + "/reglage"), reglage).andExpect(status().isOk()));
        assertThat(apres.get("types")).hasSize(8);
        assertThat(apres.get("types").findValuesAsText("intitule")).endsWith("Relevé de notes", "Changement de groupe").doesNotContain("Attestation d'inscription");
        assertThat(lire(awa, get(MIENNES)).get("types").findValuesAsText("intitule")).contains("Changement de groupe").doesNotContain("Relevé de notes");
        assertThat(lire(awa, get(MIENNES)).get("demandes")).hasSize(1);

        assertThat(refus(type("Bourse", "SIMPLE", List.of("ENSEIGNANT", "DIRECTION")))).contains("contestation");
        assertThat(refus(type("Recours", "CONTESTATION", List.of("PEDAGOGIE", "ENSEIGNANT")))).contains("un autre service décide");
        assertThat(refus(type("Bourse", "SIMPLE", List.of("DIRECTION", "DIRECTION")))).contains("qu'une fois");
        assertThat(refus(type(" changement de  GROUPE", "SIMPLE", List.of("DIRECTION")))).contains("Deux demandes");
        Map<String, Object> vide = reglage();
        types(vide).add(type("Bourse", "SIMPLE", List.of()));
        appeler(direction, put(DEMANDES + "/reglage"), vide).andExpect(status().isBadRequest());
    }

    // --- Aides ---

    private ResultActions deposer(String type, Map<String, String> plus, MockMultipartFile fichier) throws Exception {
        JsonNode trouve = null;
        for (JsonNode t : lire(awa, get(MIENNES)).get("types")) {
            trouve = t.get("intitule").asText().equals(type) ? t : trouve;
        }
        assertThat(trouve).isNotNull();
        var requete = multipart(MIENNES);
        if (fichier != null) {
            requete.file(fichier);
        }
        requete.param("typeId", trouve.get("id").asText()).param("message", "J'en ai besoin pour un stage.");
        plus.forEach(requete::param);
        return appeler(awa, requete, null);
    }

    private JsonNode deposee(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isCreated()));
    }

    private ResultActions avis(String jeton, String id, boolean favorable, String commentaire) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("favorable", favorable));
        dto.put("commentaire", commentaire);
        return appeler(jeton, post(DEMANDES + "/" + id + "/avis"), dto);
    }

    private ResultActions decider(String jeton, String id, boolean acceptee, String reponse, MockMultipartFile fichier) throws Exception {
        var requete = multipart(DEMANDES + "/" + id + "/decision");
        if (fichier != null) {
            requete.file(fichier);
        }
        requete.param("acceptee", String.valueOf(acceptee));
        if (reponse != null) {
            requete.param("reponse", reponse);
        }
        return appeler(jeton, requete, null);
    }

    /** Résultats du semestre 1 publiés il y a quelques jours : Awa a 9,50 en Algorithmique. */
    private UUID pvPublie(int jours) {
        UUID jury = UUID.randomUUID();
        UUID pv = UUID.randomUUID();
        UUID eleve = jdbc.queryForObject("SELECT eleve_id FROM univ_inscription WHERE id = ?", UUID.class, inscriptionAwa);
        jdbc.update("INSERT INTO univ_jury (id, etablissement_id, annee_id, formation_id, semestre, session, president_id, statut) VALUES (?, ?, ?, ?, 1, 1, ?, 'SIGNE')",
                jury, UNIVERSITE, annee, formation, compteKeita);
        jdbc.update("INSERT INTO univ_pv (id, etablissement_id, jury_id, version, numero, entete, signe_le, en_vigueur, publication_le, prevenus) VALUES (?, ?, ?, 1, 'PV-T-00001', ?, now(), true, ?, true)",
                pv, UNIVERSITE, jury, "{\"annee\":\"2026-2027\",\"formation\":\"Licence\",\"semestre\":1,\"session\":1,\"membres\":[],\"regles\":[]}",
                LocalDate.now().minusDays(jours).atStartOfDay());
        jdbc.update("INSERT INTO univ_pv_ligne (id, etablissement_id, pv_id, inscription_id, eleve_id, decision, detail) VALUES (?, ?, ?, ?, ?, 'AJOURNE', ?)", UUID.randomUUID(), UNIVERSITE, pv,
                inscriptionAwa, eleve, "{\"resultat\":{\"ues\":[{\"ecs\":[{\"ecId\":\"" + ec + "\",\"intitule\":\"Algorithmique\",\"moyenne\":9.50}]}]},\"decision\":\"AJOURNE\"}");
        return pv;
    }

    private UUID compte(String login) {
        return jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = ?", UUID.class, login);
    }

    private List<String> titres(UUID compte) {
        return jdbc.queryForList("SELECT titre FROM notification_interne WHERE destinataire_utilisateur_id = ? ORDER BY date_creation", String.class, compte);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> reglage() throws Exception {
        return objectMapper.convertValue(lire(direction, get(DEMANDES + "/reglage")), HashMap.class);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> types(Map<String, Object> reglage) {
        return (List<Map<String, Object>>) reglage.computeIfPresent("types", (cle, types) -> types instanceof ArrayList ? types : new ArrayList<>((List<Object>) types));
    }

    private static Map<String, Object> type(String intitule, String nature, List<String> circuit) {
        return new HashMap<>(Map.of("intitule", intitule, "nature", nature, "delaiJours", 4, "circuit", circuit, "actif", true));
    }

    private String refus(Map<String, Object> type) throws Exception {
        Map<String, Object> reglage = reglage();
        types(reglage).add(type);
        return message(appeler(direction, put(DEMANDES + "/reglage"), reglage));
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse.andExpect(status().isConflict())).get("message").asText();
    }
}
