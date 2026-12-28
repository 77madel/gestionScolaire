package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.service.ContratService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

class VacationApiTest extends PlanningTestBase {

    private static final String VACATIONS = API + "/vacations";
    private static final byte[] PDF = "%PDF-1.4 dossier".getBytes();

    @Autowired
    private ContratService contratService;

    private final UUID compteDeux = UUID.randomUUID();
    private String direction2;
    private String keitaConnecte;

    @BeforeEach
    void ouvrirUneDeuxiemeDirection() throws Exception {
        jdbc.update("INSERT INTO utilisateur (id, etablissement_id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation) "
                + "VALUES (?, ?, 'Sow', 'Binta', 'direction2.univc', ?, 'ADMINISTRATEUR', true, now())", compteDeux, UNIVERSITE, MOT_DE_PASSE);
        direction2 = jetonDe("direction2.univc");
        keitaConnecte = jetonDe("keita.planning");
    }

    @AfterEach
    void retirerLaDeuxiemeDirection() {
        jdbc.update("DELETE FROM univ_etat_ligne");
        jdbc.update("DELETE FROM univ_etat_vacation");
        jdbc.update("DELETE FROM univ_heure_validee");
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        jdbc.update("DELETE FROM refresh_token WHERE utilisateur_id = ?", compteDeux);
        jdbc.update("DELETE FROM utilisateur WHERE id = ?", compteDeux);
    }

    // --- Dossier et charge ---

    @Test
    void leDossierSignaleLesPiecesManquantes() throws Exception {
        assertThat(service(scolarite, keita).get("statut").isNull()).isTrue();
        dossier(keita, "VACATAIRE", "Assistant");
        JsonNode k = service(scolarite, keita);
        assertThat(k.get("manquantes")).extracting(JsonNode::asText).containsExactly("IDENTITE", "DIPLOME");
        assertThat(k.get("alerteContrat").asText()).isEqualTo("Aucun contrat en cours");
        assertThat(k.at("/volumes/prevues").asDouble()).isEqualTo(20);

        deposer(VACATIONS + "/enseignants/" + keita + "/pieces?type=IDENTITE").andExpect(status().isCreated());
        JsonNode fiche = fiche(scolarite, keita);
        assertThat(fiche.at("/enseignant/manquantes")).extracting(JsonNode::asText).containsExactly("DIPLOME");
        String piece = fiche.at("/pieces/0/id").asText();
        appeler(scolarite, get(VACATIONS + "/pieces/" + piece), null).andExpect(status().isOk());
        appeler(scolarite, delete(VACATIONS + "/pieces/" + piece), null).andExpect(status().isNoContent());
        assertThat(fiche(scolarite, keita).get("pieces")).isEmpty();
    }

    @Test
    void leResponsableNeVoitNiPiecesNiContratsNiMontants() throws Exception {
        dossier(keita, "VACATAIRE", null);
        JsonNode fiche = fiche(responsable, keita);
        assertThat(fiche.get("lignes")).hasSize(1);
        for (String champ : List.of("dossier", "pieces", "contrats", "etats")) {
            assertThat(fiche.get(champ).isNull()).as(champ).isTrue();
        }
        assertThat(fiche.at("/enseignant/manquantes").isNull()).isTrue();
        appeler(responsable, get(VACATIONS + "/etats?annee=" + annee), null).andExpect(status().isForbidden());
        appeler(responsable, get(VACATIONS + "/taux"), null).andExpect(status().isForbidden());
        appeler(responsable, put(VACATIONS + "/enseignants/" + keita + "/dossier"), Map.of("statut", "PERMANENT")).andExpect(status().isForbidden());
        appeler(keitaConnecte, get(VACATIONS + "/enseignants?annee=" + annee), null).andExpect(status().isForbidden());
        appeler(scolarite, get(API + "/mes-heures?annee=" + annee), null).andExpect(status().isForbidden());
    }

    @Test
    void uneSurchargeDemandeUnMotif() throws Exception {
        Map<String, Object> dossier = new HashMap<>(Map.of("statut", "PERMANENT", "heuresMax", 25));
        appeler(scolarite, put(VACATIONS + "/enseignants/" + keita + "/dossier"), dossier).andExpect(status().isNoContent());
        // TD1 est partagé avec Diarra : 4 h chacun. Avec TD2, il dépasse 25 h.
        affecter(keita, td1).andExpect(status().isNoContent());
        assertThat(service(scolarite, keita).get("service").asDouble()).isEqualTo(24);
        assertThat(service(scolarite, diarra).get("service").asDouble()).isEqualTo(12);

        Map<String, Object> dto = new HashMap<>(Map.of("enseignantId", keita, "ecId", ec, "groupeIds", List.of(td2)));
        JsonNode charge = lireCorps(appeler(responsable, post(PLANNING + "/affectations/charge"), dto));
        assertThat(charge.get("apres").asDouble()).isEqualTo(28);
        assertThat(charge.get("maximum").asInt()).isEqualTo(25);
        assertThat(message(appeler(responsable, post(PLANNING + "/affectations"), dto).andExpect(status().isConflict()))).contains("28 h", "25 h", "motif");
        dto.put("derogation", "Collègue en congé");
        appeler(responsable, post(PLANNING + "/affectations"), dto).andExpect(status().isNoContent());
        assertThat(fiche(scolarite, keita).get("lignes")).filteredOn(l -> l.get("type").asText().equals("TD")).first()
                .satisfies(l -> assertThat(l.get("derogation").asText()).isEqualTo("Collègue en congé"));
    }

    // --- Contrats ---

    @Test
    void lesContratsNeSeRecouvrentPasEtPreviennentAvantLaFin() throws Exception {
        assertThat(message(contrat(keita, JOUR.minusDays(30), JOUR.plusDays(10), null, null).andExpect(status().isConflict()))).contains("statut");
        dossier(keita, "VACATAIRE", null);
        contrat(keita, JOUR.minusDays(30), JOUR.plusDays(10), 50, null).andExpect(status().isCreated());
        contrat(keita, JOUR.plusDays(10), null, null, null).andExpect(status().isConflict());
        assertThat(service(scolarite, keita).get("alerteContrat").asText()).startsWith("Contrat jusqu'au");

        signaler();
        signaler();
        assertThat(notifications(compteDeux)).isEqualTo(1);
        assertThat(notifications(compteKeita)).isEqualTo(1);

        String id = fiche(scolarite, keita).at("/contrats/0/id").asText();
        assertThat(texte(scolarite, VACATIONS + "/contrats/" + id + "/document")).contains("CONTRAT DE VACATION", "50 h au plus");
        assertThat(texte(keitaConnecte, API + "/mes-heures/contrats/" + id)).contains("Oumar Keita");
        deposer(VACATIONS + "/contrats/" + id + "/signe").andExpect(status().isNoContent());
        appeler(scolarite, delete(VACATIONS + "/contrats/" + id), null).andExpect(status().isConflict());
        appeler(scolarite, post(VACATIONS + "/contrats/" + id + "/arreter"), Map.of("dernierJour", JOUR.plusDays(20).toString(), "motif", "Départ")).andExpect(status().isConflict());
        appeler(scolarite, post(VACATIONS + "/contrats/" + id + "/arreter"), Map.of("dernierJour", JOUR.minusDays(1).toString(), "motif", "Départ")).andExpect(status().isNoContent());
        contrat(keita, JOUR, null, null, null).andExpect(status().isCreated());
    }

    // --- Contrôle et paiement ---

    @Test
    void uneHeurePasseParDeuxPersonnesPuisSePaieUneFois() throws Exception {
        dossier(keita, "VACATAIRE", "Assistant");
        String s = seance(keita, cm, 5, "PLANIFIEE");
        assertThat(message(valider(responsable, s).andExpect(status().isConflict()))).contains("pas déclarée faite");
        declarer(keitaConnecte, s).andExpect(status().isOk());
        approuver(direction, s).andExpect(status().isConflict());
        valider(scolarite, s).andExpect(status().isForbidden());
        valider(direction, s).andExpect(status().isNoContent());
        assertThat(message(approuver(direction, s).andExpect(status().isConflict()))).contains("une autre personne");
        assertThat(message(appeler(keitaConnecte, post(PLANNING + "/seances/" + s + "/faite"), Map.of("faite", false)).andExpect(status().isConflict()))).contains("déjà validée");
        approuver(responsable, s).andExpect(status().isForbidden());
        approuver(direction2, s).andExpect(status().isNoContent());
        assertThat(fiche(scolarite, keita).at("/lignes/0/volumes/approuvees").asDouble()).isEqualTo(2);

        // Ni contrat ni prix : l'heure reste bloquée, avec la raison.
        assertThat(aPayer(keita).at("/blocages/0/motif").asText()).contains("Aucun contrat");
        contrat(keita, JOUR.minusDays(30), null, null, null).andExpect(status().isCreated());
        assertThat(aPayer(keita).at("/blocages/0/motif").asText()).contains("Aucun prix");
        appeler(scolarite, post(VACATIONS + "/etats"), saisie(keita)).andExpect(status().isConflict());
        taux(null, null, 5000, JOUR.minusDays(50));
        taux("assistant", "CM", 7500, JOUR.minusDays(10));
        taux("Assistant", "CM", 9000, JOUR.minusDays(2));
        assertThat(aPayer(keita).get("net").asLong()).isEqualTo(15000);

        JsonNode etat = lireCorps(appeler(scolarite, post(VACATIONS + "/etats"), saisie(keita)).andExpect(status().isCreated()));
        String id = etat.at("/etat/id").asText();
        assertThat(etat.at("/etat/numero").asText()).startsWith("VAC-");
        appeler(scolarite, post(VACATIONS + "/etats"), saisie(keita)).andExpect(status().isConflict());
        assertThat(message(renvoyer(direction2, s).andExpect(status().isConflict()))).contains("état de vacation");
        Map<String, Object> paiement = Map.of("payeLe", JOUR.toString(), "mode", "MOBILE_MONEY", "reference", "OM-12");
        assertThat(message(appeler(scolarite, post(VACATIONS + "/etats/" + id + "/payer"), paiement).andExpect(status().isConflict()))).contains("une autre personne");
        appeler(direction, post(VACATIONS + "/etats/" + id + "/payer"), Map.of("payeLe", JOUR.toString(), "mode", "VIREMENT")).andExpect(status().isConflict());
        appeler(direction, post(VACATIONS + "/etats/" + id + "/payer"), paiement).andExpect(status().isOk());
        assertThat(etapes(keitaConnecte).get("PAYEE").asInt()).isEqualTo(1);
        assertThat(texte(keitaConnecte, API + "/mes-heures/etats/" + id)).contains("15 000 FCFA", "OM-12");
        appeler(scolarite, get(VACATIONS + "/etats/classeur?annee=" + annee), null).andExpect(status().isOk());

        appeler(scolarite, post(VACATIONS + "/etats/" + id + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isForbidden());
        appeler(direction, post(VACATIONS + "/etats/" + id + "/annuler"), Map.of("motif", "Erreur")).andExpect(status().isOk());
        assertThat(etapes(scolarite).get("APPROUVEE").asInt()).isEqualTo(1);
        appeler(scolarite, post(VACATIONS + "/etats"), saisie(keita)).andExpect(status().isCreated());
    }

    @Test
    void uneHeureRenvoyeeRedevientADeclarer() throws Exception {
        String s = seance(keita, cm, 5, "FAITE");
        valider(responsable, s).andExpect(status().isNoContent());
        assertThat(message(renvoyer(responsable, s).andExpect(status().isConflict()))).contains("réservé à la direction");
        renvoyer(direction, s).andExpect(status().isNoContent());
        assertThat(etapes(responsable).get("NON_DECLAREE").asInt()).isEqualTo(1);
        assertThat(notifications(compteKeita)).isEqualTo(1);
        declarer(keitaConnecte, s).andExpect(status().isOk());
        renvoyer(responsable, s).andExpect(status().isNoContent());
    }

    @Test
    void unPermanentNEstPayeQuAuDelaDeSonService() throws Exception {
        dossier(keita, "PERMANENT", null);
        taux(null, null, 6000, JOUR.minusDays(50));
        List<String> ids = new ArrayList<>();
        for (int jour : List.of(12, 10, 8)) {
            ids.add(seance(keita, cm, jour, "FAITE"));
        }
        valider(responsable, ids.toArray(String[]::new)).andExpect(status().isNoContent());
        approuver(direction, ids.toArray(String[]::new)).andExpect(status().isNoContent());
        assertThat(aPayer(keita).get("probleme").asText()).contains("heures dues");

        // Une heure de cours compte pour 1,5 : 9 h de service, dont 4 dues. La deuxième séance est partagée.
        reglage(150, 4, "10");
        JsonNode a = aPayer(keita);
        assertThat(a.at("/lignes/0/payees").asInt()).isZero();
        assertThat(a.at("/lignes/1/service").asInt()).isEqualTo(60);
        assertThat(a.at("/lignes/1/payees").asInt()).isEqualTo(80);
        assertThat(a.at("/lignes/2/payees").asInt()).isEqualTo(120);
        assertThat(a.get("brut").asLong()).isEqualTo(20000);
        assertThat(a.get("net").asLong()).isEqualTo(18000);
        appeler(scolarite, post(VACATIONS + "/etats"), saisie(keita)).andExpect(status().isCreated());

        // Le service de l'année est déjà rempli : l'heure suivante se paie en entier.
        String suivante = seance(keita, cm, 3, "FAITE");
        valider(responsable, suivante).andExpect(status().isNoContent());
        approuver(direction, suivante).andExpect(status().isNoContent());
        assertThat(aPayer(keita).get("brut").asLong()).isEqualTo(12000);
        assertThat(texte(scolarite, VACATIONS + "/enseignants/" + keita + "/service?annee=" + annee)).contains("FICHE DE SERVICE", "1,5 h");
        assertThat(texte(keitaConnecte, API + "/mes-heures/document?annee=" + annee)).contains("En paiement", "Approuvée");
    }

    @Test
    void lesHeuresDuContratSEpuisent() throws Exception {
        dossier(keita, "VACATAIRE", null);
        contrat(keita, JOUR.minusDays(30), null, 3, 4000).andExpect(status().isCreated());
        String[] ids = {seance(keita, cm, 9, "FAITE"), seance(keita, cm, 7, "FAITE")};
        valider(responsable, ids).andExpect(status().isNoContent());
        approuver(direction, ids).andExpect(status().isNoContent());
        JsonNode a = aPayer(keita);
        assertThat(a.get("brut").asLong()).isEqualTo(8000);
        assertThat(a.at("/blocages/0/motif").asText()).contains("épuisées");
    }

    // --- Aides ---

    private String seance(UUID enseignant, UUID groupe, int joursAvant, String statut) {
        UUID id = UUID.randomUUID();
        LocalDateTime debut = JOUR.minusDays(joursAvant).atTime(8, 0);
        jdbc.update("INSERT INTO univ_seance (id, etablissement_id, annee_id, ec_id, enseignant_id, salle_id, type, debut, fin, publiee, statut) VALUES (?, ?, ?, ?, ?, ?, 'CM', ?, ?, true, ?)",
                id, UNIVERSITE, annee, ec, enseignant, grande, debut, debut.plusHours(2), statut);
        jdbc.update("INSERT INTO univ_seance_groupe (etablissement_id, seance_id, groupe_id, debut, fin, occupe) VALUES (?, ?, ?, ?, ?, true)", UNIVERSITE, id, groupe, debut, debut.plusHours(2));
        return id.toString();
    }

    private void dossier(UUID enseignant, String statut, String grade) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("statut", statut));
        dto.put("grade", grade);
        appeler(scolarite, put(VACATIONS + "/enseignants/" + enseignant + "/dossier"), dto).andExpect(status().isNoContent());
    }

    private ResultActions contrat(UUID enseignant, LocalDate debut, LocalDate fin, Integer heures, Integer taux) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("objet", "Cours d'algorithmique", "debut", debut.toString()));
        dto.put("fin", fin == null ? null : fin.toString());
        dto.put("heures", heures);
        dto.put("taux", taux);
        return appeler(scolarite, post(VACATIONS + "/enseignants/" + enseignant + "/contrats"), dto);
    }

    private void taux(String grade, String type, int montant, LocalDate depuis) throws Exception {
        Map<String, Object> dto = new HashMap<>(Map.of("montant", montant, "depuis", depuis.toString()));
        dto.put("grade", grade);
        dto.put("type", type);
        appeler(direction, post(VACATIONS + "/taux"), dto).andExpect(status().isCreated());
        appeler(direction, post(VACATIONS + "/taux"), dto).andExpect(status().isConflict());
    }

    private void reglage(int poidsCm, int dues, String retenue) throws Exception {
        List<Map<String, Object>> statuts = new ArrayList<>();
        for (String statut : List.of("PERMANENT", "VACATAIRE", "MISSIONNAIRE")) {
            statuts.add(Map.of("statut", statut, "heuresDues", statut.equals("PERMANENT") ? dues : 0, "contratExige", !statut.equals("PERMANENT"), "retenue", retenue, "pieces", List.of("CV")));
        }
        Map<String, Object> dto = Map.of("poidsCm", poidsCm, "poidsTd", 100, "poidsTp", 100, "alerteJours", 30, "statuts", statuts);
        appeler(scolarite, put(VACATIONS + "/reglage"), dto).andExpect(status().isForbidden());
        appeler(direction, put(VACATIONS + "/reglage"), dto).andExpect(status().isOk());
    }

    private ResultActions valider(String jeton, String... ids) throws Exception {
        return appeler(jeton, post(VACATIONS + "/heures/valider?annee=" + annee), Map.of("seances", ids));
    }

    private ResultActions approuver(String jeton, String... ids) throws Exception {
        return appeler(jeton, post(VACATIONS + "/heures/approuver?annee=" + annee), Map.of("seances", ids));
    }

    private ResultActions renvoyer(String jeton, String... ids) throws Exception {
        return appeler(jeton, post(VACATIONS + "/heures/renvoyer?annee=" + annee), Map.of("seances", ids, "motif", "Salle vide"));
    }

    private JsonNode service(String jeton, UUID id) throws Exception {
        for (JsonNode e : lire(jeton, get(VACATIONS + "/enseignants?annee=" + annee))) {
            if (e.get("id").asText().equals(id.toString())) {
                return e;
            }
        }
        throw new AssertionError("Enseignant absent");
    }

    private JsonNode fiche(String jeton, UUID id) throws Exception {
        return lire(jeton, get(VACATIONS + "/enseignants/" + id + "?annee=" + annee));
    }

    private JsonNode etapes(String jeton) throws Exception {
        String chemin = jeton.equals(keitaConnecte) ? "/mes-heures/seances" : "/vacations/heures";
        return lire(jeton, get(API + chemin + "?annee=" + annee)).get("nombres");
    }

    private JsonNode aPayer(UUID id) throws Exception {
        JsonNode liste = lire(scolarite, get(VACATIONS + "/etats/a-payer?annee=" + annee + "&jusquAu=" + JOUR));
        assertThat(liste).hasSize(1);
        assertThat(liste.at("/0/enseignantId").asText()).isEqualTo(id.toString());
        return liste.get(0);
    }

    private Map<String, Object> saisie(UUID enseignant) {
        return Map.of("annee", annee, "enseignant", enseignant, "jusquAu", JOUR.toString());
    }

    private ResultActions deposer(String chemin) throws Exception {
        return mockMvc.perform(multipart(chemin).file(new MockMultipartFile("fichier", "piece.pdf", "application/pdf", PDF)).header("Authorization", scolarite));
    }

    private String texte(String jeton, String chemin) throws Exception {
        byte[] pdf = appeler(jeton, get(chemin), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String message(ResultActions reponse) throws Exception {
        return lireCorps(reponse).get("message").asText();
    }

    private void signaler() {
        TenantContext.set(UNIVERSITE);
        try {
            contratService.signalerFins();
        } finally {
            TenantContext.clear();
        }
    }
}
