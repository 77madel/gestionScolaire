package com.gestionscolaire.universite;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.universite.service.EnvoiMessages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Modèles, preuve d'envoi, limite de SMS et annonces ciblées (EF-POR-04 à 08). */
@Tag("universite")
class MessageApiTest extends PlanningTestBase {

    @MockBean
    private EmailGateway emailGateway;
    @MockBean
    private SmsGateway smsGateway;
    @Autowired
    private EnvoiMessages envoi;

    @BeforeEach
    void preparerContacts() throws Exception {
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        when(emailGateway.estConfiguree()).thenReturn(true);
        when(smsGateway.estConfiguree()).thenReturn(true);
        contact(inscriptionAwa, "70112233", "awa@test.ml");
        contact(etudiant("P-0002", "Kone", "Issa", null), "70445566", null);
        jdbc.update("DELETE FROM univ_message");
    }

    @Test
    void uneAnnonceNeVaQuASaCible() throws Exception {
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        when(smsGateway.envoyer(any(), any())).thenReturn(true);
        UUID bah = etudiant("P-0003", "Bah", "Sira", null);
        contact(bah, "70778899", "sira@test.ml");
        jdbc.update("DELETE FROM univ_groupe_membre WHERE inscription_id = ? AND groupe_id = ?", bah, td1);

        Map<String, Object> annonce = annonce("GROUPE", Map.of("groupeId", td1, "parEmail", true, "parSms", true));
        JsonNode apercu = json(scolarite, "/annonces/apercu", annonce);
        assertThat(apercu.get("etudiants").asInt()).isEqualTo(2);
        assertThat(apercu.get("emails").asInt()).isEqualTo(1);
        assertThat(apercu.get("sms").asInt()).isEqualTo(2);
        assertThat(apercu.at("/message/texte").asText()).startsWith("Bonjour ").contains("Le TD de lundi est annulé.");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_message", Integer.class)).isZero();

        String id = creer(scolarite, "/annonces", annonce).get("id").asText();
        envoi.envoyer();
        verify(emailGateway).envoyer(eq("awa@test.ml"), eq("TD annulé"), contains("Awa Diallo"));
        verify(smsGateway).envoyer(eq("+22370112233"), contains("Le TD de lundi est annulé."));
        verify(smsGateway).envoyer(eq("+22370445566"), any());
        verify(smsGateway, times(2)).envoyer(any(), any());
        assertThat(notifications(compteAwa)).isEqualTo(1);

        JsonNode liste = lire(scolarite, get(API + "/annonces").param("annee", annee.toString()));
        assertThat(liste.at("/0/destinataires").asInt()).isEqualTo(2);
        assertThat(liste.at("/0/envoyes").asInt()).isEqualTo(3);
        assertThat(liste.at("/0/nonRemis").asInt()).isEqualTo(1);
        // Issa n'a pas de courriel : la preuve le dit.
        JsonNode sans = lire(scolarite, get(API + "/messages").param("statut", "SANS_ADRESSE").param("annonce", id));
        assertThat(sans.at("/lignes/0/destinataire").asText()).isEqualTo("Issa Kone");

        appeler(responsable, post(API + "/annonces/" + id + "/retirer"), null).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/annonces/" + id + "/retirer"), null).andExpect(status().isOk());
        assertThat(notifications(compteAwa)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_message WHERE statut = 'ENVOYE'", Integer.class)).isEqualTo(3);
    }

    @Test
    void lesEnseignantsDeLaCibleSontPrevenus() throws Exception {
        JsonNode td = json(scolarite, "/annonces/apercu", annonce("GROUPE", Map.of("groupeId", td2, "etudiants", false, "enseignants", true)));
        assertThat(td.get("enseignants").asInt()).isEqualTo(1);
        assertThat(td.get("nonJoints").asInt()).isEqualTo(1);
        assertThat(json(scolarite, "/annonces/apercu", annonce("FORMATION", Map.of("formationId", formation, "enseignants", true))).get("enseignants").asInt()).isEqualTo(2);
        assertThat(json(scolarite, "/annonces/apercu", annonce("FORMATION", Map.of("formationId", formation, "niveau", 2, "enseignants", true))).get("enseignants").asInt()).isZero();
        assertThat(json(scolarite, "/annonces/apercu", annonce("UNIVERSITE", Map.of())).get("etudiants").asInt()).isEqualTo(2);
        appeler(scolarite, post(API + "/annonces"), annonce("FORMATION", Map.of("formationId", formation, "niveau", 2))).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/annonces"), annonce("UNIVERSITE", Map.of("etudiants", false))).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/annonces"), annonce("GROUPE", Map.of())).andExpect(status().isConflict());
    }

    @Test
    void unMessageNonRemisSeVoitEtSeRenvoie() throws Exception {
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(false);
        creer(scolarite, "/annonces", annonce("FORMATION", Map.of("formationId", formation, "parEmail", true)));
        for (int essai = 1; essai <= 3; essai++) {
            envoi.envoyer();
            // Un nouvel essai attend quelques minutes.
            envoi.envoyer();
            verify(emailGateway, times(essai)).envoyer(any(), any(), any());
            jdbc.update("UPDATE univ_message SET prochain_le = now() - interval '1 minute' WHERE statut = 'EN_ATTENTE'");
        }
        JsonNode echec = lire(scolarite, get(API + "/messages").param("statut", "ECHEC"));
        assertThat(echec.get("total").asInt()).isEqualTo(1);
        assertThat(echec.at("/lignes/0/erreur").asText()).contains("3 fois");

        // L'adresse corrigée entre-temps est utilisée.
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        jdbc.update("UPDATE univ_coordonnees SET email = 'nouvelle@test.ml' WHERE email = 'awa@test.ml'");
        List<String> tous = lire(scolarite, get(API + "/messages")).get("lignes").findValuesAsText("id");
        JsonNode renvoi = json(scolarite, "/messages/renvoi", Map.of("ids", tous));
        assertThat(renvoi.get("renvoyes").asInt()).isEqualTo(1);
        assertThat(renvoi.get("impossibles").asInt()).isEqualTo(1);
        envoi.envoyer();
        verify(emailGateway).envoyer(eq("nouvelle@test.ml"), any(), any());
        assertThat(lire(scolarite, get(API + "/messages").param("recherche", "NOUVELLE")).at("/lignes/0/statut").asText()).isEqualTo("ENVOYE");
        // Ce qui est parti ne repart pas.
        assertThat(json(scolarite, "/messages/renvoi", Map.of("ids", tous)).get("renvoyes").asInt()).isZero();
        appeler(responsable, get(API + "/messages"), null).andExpect(status().isForbidden());
    }

    @Test
    void laLimiteDeSmsEstRespectee() throws Exception {
        when(smsGateway.envoyer(any(), any())).thenReturn(true);
        jdbc.update("DELETE FROM notification_interne WHERE etablissement_id = ?", UNIVERSITE);
        appeler(scolarite, put(API + "/messagerie/reglage"), Map.of("smsPlafond", 3, "smsAlerte", 60)).andExpect(status().isForbidden());
        appeler(direction, put(API + "/messagerie/reglage"), Map.of("smsPlafond", 3, "smsAlerte", 60)).andExpect(status().isOk());
        Map<String, Object> annonce = annonce("FORMATION", Map.of("formationId", formation, "parSms", true));
        creer(scolarite, "/annonces", annonce);
        // Deux SMS attendent : il n'en reste qu'un.
        appeler(scolarite, post(API + "/annonces"), annonce).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("il en reste 1")));
        envoi.envoyer();
        assertThat(jdbc.queryForList("SELECT titre FROM notification_interne WHERE lien_cible = '/universite/reglages-messages'", String.class)).containsOnly("Limite de SMS bientôt atteinte").hasSize(1);

        // La limite baissée arrête aussi ce qui était déjà en attente.
        jdbc.update("UPDATE univ_message SET statut = 'EN_ATTENTE', prochain_le = now(), envoye_le = NULL WHERE id = (SELECT id FROM univ_message LIMIT 1)");
        appeler(direction, put(API + "/messagerie/reglage"), Map.of("smsPlafond", 1, "smsAlerte", 60)).andExpect(status().isOk());
        envoi.envoyer();
        verify(smsGateway, times(2)).envoyer(any(), any());
        assertThat(lire(scolarite, get(API + "/messages").param("statut", "PLAFOND")).get("total").asInt()).isEqualTo(1);
        JsonNode resume = lire(scolarite, get(API + "/messages/resume"));
        assertThat(resume.get("smsEnvoyes").asInt()).isEqualTo(1);
        assertThat(resume.get("smsPlafond").asInt()).isEqualTo(1);
    }

    @Test
    void lesModelesSeReglentAvecUnApercu() throws Exception {
        String absence = API + "/messagerie/modeles/ABSENCE";
        Map<String, Object> modele = Map.of("parEmail", true, "parSms", false, "objet", "{titre} - {matricule}", "texte", "Cher(e) {prenom}, {message}", "texteSms", "{message}");
        JsonNode apercu = json(direction, "/messagerie/modeles/ABSENCE/apercu", modele);
        assertThat(apercu.get("objet").asText()).isEqualTo("Justificatif accepté - ETU-2026-00042");
        assertThat(apercu.get("segments").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_modele_message", Integer.class)).isZero();
        appeler(direction, put(absence), remplacer(modele, "texte", "Bonjour {prenon} {message}")).andExpect(status().isConflict());
        appeler(direction, put(absence), remplacer(modele, "texte", "Bonjour")).andExpect(status().isConflict());
        appeler(scolarite, get(API + "/messagerie/modeles"), null).andExpect(status().isForbidden());

        // Par défaut, une réponse à un justificatif ne va que dans l'application ; ensuite, aussi par courriel.
        justifier();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_message", Integer.class)).isZero();
        appeler(direction, put(absence), modele).andExpect(status().isOk()).andExpect(jsonPath("$.modifie").value(true));
        justifier();
        assertThat(jdbc.queryForObject("SELECT objet || ' / ' || contenu FROM univ_message", String.class)).startsWith("Justificatif accepté - P-0001 / Cher(e) Awa, Votre justificatif");
        assertThat(notifications(compteAwa)).isEqualTo(2);
        appeler(direction, delete(absence), null).andExpect(status().isOk()).andExpect(jsonPath("$.parEmail").value(false)).andExpect(jsonPath("$.modifie").value(false));
    }

    @Test
    void leCodeDAccesNeResteNulPart() throws Exception {
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        UUID campagne = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_campagne (id, etablissement_id, annee_id, formation_id, niveau, debut, fin, capacite, en_ligne) VALUES (?, ?, ?, ?, 1, ?, ?, 10, true)",
                campagne, UNIVERSITE, annee, formation, JOUR.minusDays(1), JOUR.plusDays(20));
        JsonNode acces = objectMapper.readTree(appeler(null, post("/api/public/candidatures/" + UNIVERSITE), Map.of("campagneId", campagne, "nom", "Sow", "prenom", "Ali", "telephone", "70000001",
                "email", "ali@test.ml")).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsByteArray());
        String code = acces.get("code").asText();
        assertThat(lire(scolarite, get(API + "/messages")).toString()).contains("[code d'accès]").doesNotContain(code);
        envoi.envoyer();
        ArgumentCaptor<String> texte = ArgumentCaptor.forClass(String.class);
        verify(emailGateway).envoyer(eq("ali@test.ml"), anyString(), texte.capture());
        assertThat(texte.getValue()).contains(code);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM univ_message WHERE secret IS NOT NULL OR contenu LIKE '%' || ? || '%'", Integer.class, code)).isZero();
    }

    @Test
    void unCompteLimiteNEcritQuASaFormation() throws Exception {
        String autre = creer(direction, "/formations", formationDto(creer(direction, "/unites", Map.of("type", "FACULTE", "code", "FDR", "intitule", "Droit")).get("id").asText(), "LDROIT", 2)).get("id").asText();
        UUID compte = jdbc.queryForObject("SELECT id FROM utilisateur WHERE login = 'scol.univc'", UUID.class);
        creer(direction, "/annonces", annonce("FORMATION", Map.of("formationId", formation, "parEmail", true)));
        String message = lire(scolarite, get(API + "/messages")).at("/lignes/0/id").asText();
        String perimetre = API + "/securite/droits/comptes/" + compte + "/perimetre";
        appeler(direction, put(perimetre), Map.of("unites", List.of(), "formations", List.of(autre))).andExpect(status().isOk());
        assertThat(lire(scolarite, get(API + "/messages")).get("total").asInt()).isZero();
        assertThat(lire(scolarite, get(API + "/annonces").param("annee", annee.toString()))).isEmpty();
        appeler(scolarite, post(API + "/messages/renvoi"), Map.of("ids", List.of(message))).andExpect(status().isForbidden());
        appeler(scolarite, post(API + "/annonces/apercu"), annonce("FORMATION", Map.of("formationId", formation))).andExpect(status().isForbidden());
        appeler(scolarite, post(API + "/annonces/apercu"), annonce("UNIVERSITE", Map.of())).andExpect(status().isConflict());
        appeler(scolarite, post(API + "/annonces/apercu"), annonce("FORMATION", Map.of("formationId", autre))).andExpect(status().isOk());
        appeler(direction, put(perimetre), Map.of("unites", List.of(), "formations", List.of(formation))).andExpect(status().isOk());
        assertThat(lire(scolarite, get(API + "/messages")).get("total").asInt()).isEqualTo(2);
        verify(smsGateway, never()).envoyer(any(), any());
    }

    private void justifier() throws Exception {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO univ_justificatif (id, etablissement_id, eleve_id, debut, fin, motif, statut, depose_le) SELECT ?, ?, eleve_id, ?, ?, 'Maladie', 'DEPOSE', now() FROM univ_inscription WHERE id = ?",
                id, UNIVERSITE, PASSE, PASSE, inscriptionAwa);
        appeler(scolarite, post(API + "/presences/justificatifs/" + id + "/decision"), Map.of("accepte", true)).andExpect(status().isOk());
    }

    private void contact(UUID inscription, String telephone, String email) {
        jdbc.update("INSERT INTO univ_coordonnees (eleve_id, etablissement_id, telephone, email, mise_a_jour_le) SELECT eleve_id, ?, ?, ?, now() FROM univ_inscription WHERE id = ?",
                UNIVERSITE, telephone, email, inscription);
    }

    private JsonNode json(String jeton, String chemin, Object corps) throws Exception {
        return lireCorps(appeler(jeton, post(API + chemin), corps).andExpect(status().isOk()));
    }

    private Map<String, Object> annonce(String cible, Map<String, Object> plus) {
        Map<String, Object> annonce = new HashMap<>(Map.of("anneeId", annee, "titre", "TD annulé", "texte", "Le TD de lundi est annulé.", "cible", cible, "etudiants", true, "enseignants", false,
                "parEmail", false, "parSms", false));
        annonce.putAll(plus);
        return annonce;
    }

    private static Map<String, Object> remplacer(Map<String, Object> modele, String champ, Object valeur) {
        Map<String, Object> copie = new HashMap<>(modele);
        copie.put(champ, valeur);
        return copie;
    }
}
