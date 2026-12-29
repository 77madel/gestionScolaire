package com.gestionscolaire.messages;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.gateway.*;
import com.gestionscolaire.gateway.WhatsAppGateway.Resultat;
import com.gestionscolaire.support.EcoleNeuveTest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.*;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@TestPropertySource(properties = {"app.whatsapp.secret=cle-de-test", "app.whatsapp.verification=mot-de-test"})
class MessagesEcoleTest extends EcoleNeuveTest {

    @MockitoBean private SmsGateway sms;
    @MockitoBean private EmailGateway email;
    @MockitoBean private WhatsAppGateway whatsapp;
    @Autowired private EnvoiMessagesFamilles envoi;

    private String classe, binta, mere, tuteur, numeroWhatsapp;

    @BeforeEach
    void preparer() {
        when(sms.estConfiguree()).thenReturn(true);
        when(sms.envoyer(any(), any())).thenReturn(true);
        when(whatsapp.estConfiguree()).thenReturn(true);
        // Les messages des autres essais restent où ils sont.
        jdbc.update("DELETE FROM message_famille");
        jdbc.update("UPDATE etablissement SET nom = 'Ecole Test', telephone = '20220000' WHERE id = ?::uuid", ecole);
        classe = classe("7e A", 60);
        binta = eleve(classe, "Traoré", "Binta", "F");
        mere = parent(binta);
        tuteur = jdbc.queryForObject("SELECT t.id::text FROM tuteur t JOIN utilisateur u ON u.id = t.utilisateur_id WHERE u.login = ?", String.class, mere);
        numeroWhatsapp = "1" + (System.nanoTime() % 1_000_000_000_000L + 1_000_000_000_000L);
    }

    @Test
    void uneAnnonceSEstimePuisPartEnUnSeulSmsParFamille() throws Exception {
        jdbc.update("INSERT INTO eleve_tuteur (eleve_id, tuteur_id, lien_parente, tuteur_principal, etablissement_id) VALUES (?::uuid, ?::uuid, 'Mère', true, ?::uuid)", eleve(classe, "Traoré", "Issa", "M"), tuteur, ecole);
        eleve(classe, "Sans", "Parent", "M");
        Map<String, Object> annonce = annonce("CLASSE", classe, "Pas de cours", "Pas de cours demain à cause de la fête.");

        JsonNode estimation = corps(200, HttpMethod.POST, "/api/messages-ecole/annonces/estimation", direction, annonce);
        assertThat(estimation.get("destinataires").asInt()).isEqualTo(1);
        assertThat(estimation.get("canaux").get("SMS").asInt()).isEqualTo(1);
        assertThat(estimation.get("cout").asInt()).isEqualTo(25);

        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce);
        assertThat(messages(mere)).containsExactly("Pas de cours : Pas de cours demain à cause de la fête.");
        envoi.envoyer();
        envoi.envoyer();
        verify(sms, times(1)).envoyer("+22370000000", "Ecole Test : Pas de cours demain a cause de la fete.");

        JsonNode suivi = corps(200, HttpMethod.GET, "/api/messages-ecole/annonces", direction, null).get("content").get(0);
        assertThat(suivi.get("suivi").get("ENVOYE").asInt()).isEqualTo(1);
        assertThat(corps(200, HttpMethod.GET, "/api/messages-ecole?q=fanta", direction, null).get("content")).hasSize(2);
        assertThat(corps(200, HttpMethod.GET, "/api/espace-eleve/messages", mere, null).get("messages")).hasSize(1);
    }

    @Test
    void plusDeCinquanteFamillesDemandentUneConfirmation() throws Exception {
        for (int i = 0; i < 50; i++) {
            parent(eleve(classe, "Diarra", "Élève" + i, "M"));
        }
        Map<String, Object> annonce = annonce("ETABLISSEMENT", null, "Réunion", "Réunion samedi.");
        assertThat(texte(409, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce)).contains("51 familles").contains("1275 F CFA");
        annonce.put("confirme", true);
        assertThat(corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce).get("destinataires").asInt()).isEqualTo(51);
    }

    @Test
    void laLimiteDuMoisArreteLesSms_etPrevientLaDirectionUneFois() throws Exception {
        regler(false, null, 100);
        for (int i = 0; i < 5; i++) {
            corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Info " + i, "Message numéro " + i));
            envoi.envoyer();
        }
        verify(sms, times(4)).envoyer(any(), any());
        assertThat(statuts("SMS")).containsExactly("ENVOYE", "ENVOYE", "ENVOYE", "ENVOYE", "PLAFOND");
        assertThat(messages(direction)).filteredOn(m -> m.startsWith("Budget des messages")).hasSize(1);
        assertThat(corps(200, HttpMethod.GET, "/api/reglage-messages", direction, null).get("depense").decimalValue()).isEqualByComparingTo(BigDecimal.valueOf(100));
    }

    @Test
    void lesSmsQuiAttendentPourUneMemePersonnePartentEnsemble() throws Exception {
        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "A", "La cantine ouvre lundi."));
        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "B", "Pensez aux tenues."));
        envoi.envoyer();
        verify(sms, times(1)).envoyer(any(), any());
        verify(sms).envoyer("+22370000000", jdbc.queryForObject("SELECT contenu FROM message_famille WHERE canal = 'SMS' AND cout > 0", String.class).equals("Ecole Test : Pensez aux tenues.")
                ? "Ecole Test : Pensez aux tenues. La cantine ouvre lundi." : "Ecole Test : La cantine ouvre lundi. Pensez aux tenues.");
        assertThat(jdbc.queryForObject("SELECT SUM(cout) FROM message_famille", Integer.class)).isEqualTo(25);
    }

    @Test
    void enModeDEssaiRienNeSort() throws Exception {
        regler(true, null, null);
        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Essai", "Bonjour."));
        envoi.envoyer();
        verify(sms, never()).envoyer(any(), any());
        assertThat(statuts("SMS")).containsExactly("ESSAI");
    }

    @Test
    void whatsappDemandeLAccord_puisSertDAbord_etLeSmsPrendLeRelais() throws Exception {
        regler(false, numeroWhatsapp, null);
        appel(204, HttpMethod.PUT, "/api/reglage-messages/modeles/ACCORD", direction, Map.of("whatsappNom", "accord"));
        appel(204, HttpMethod.PUT, "/api/reglage-messages/modeles/ANNONCE", direction, Map.of("whatsappNom", "annonce_v1"));
        when(whatsapp.envoyerModele(any(), any(), any(), any())).thenAnswer(i -> new Resultat("wamid." + id(), null, false, false));
        when(whatsapp.envoyerTexte(any(), any(), any())).thenAnswer(i -> new Resultat("wamid." + id(), null, false, false));

        assertThat(corps(200, HttpMethod.POST, "/api/reglage-messages/accords", direction, null).get("familles").asInt()).isEqualTo(1);
        envoi.envoyer();
        verify(whatsapp).envoyerModele(numeroWhatsapp, "+22370000000", "accord", List.of("Ecole Test"));

        assertThat(recevoir(message("Oui !"), "cle-de-test")).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT whatsapp_accord_le IS NOT NULL FROM tuteur WHERE id = ?::uuid", Boolean.class, tuteur)).isTrue();
        assertThat(recevoir(message("STOP"), "mauvaise-cle")).isEqualTo(403);

        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Info", "Bonjour à tous."));
        envoi.envoyer();
        verify(whatsapp).envoyerModele(numeroWhatsapp, "+22370000000", "annonce_v1", List.of("Ecole Test", "Bonjour à tous."));
        verify(sms, never()).envoyer(any(), any());
        String reference = jdbc.queryForObject("SELECT reference FROM message_famille WHERE type = 'ANNONCE' AND canal = 'WHATSAPP'", String.class);
        recevoir(statut(reference, "delivered"), "cle-de-test");
        recevoir(statut(reference, "read"), "cle-de-test");
        recevoir(statut(reference, "delivered"), "cle-de-test");
        assertThat(jdbc.queryForObject("SELECT statut FROM message_famille WHERE reference = ?", String.class, reference)).isEqualTo("LU");

        // Un message parti mais jamais arrivé : le SMS part après le délai, une seule fois.
        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Info", "Deuxième message."));
        envoi.envoyer();
        envoi.secourir();
        verify(sms, never()).envoyer(any(), any());
        jdbc.update("UPDATE message_famille SET envoye_le = now()::timestamp - interval '61 minutes' WHERE statut = 'ENVOYE' AND type = 'ANNONCE'");
        envoi.secourir();
        envoi.secourir();
        envoi.envoyer();
        verify(sms, times(1)).envoyer("+22370000000", "Ecole Test : Deuxieme message.");

        // Refusé par WhatsApp : le SMS part tout de suite.
        when(whatsapp.envoyerModele(any(), any(), any(), any())).thenReturn(new Resultat(null, "Ce numéro ne reçoit pas les messages WhatsApp.", true, true));
        corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Info", "Troisième message."));
        envoi.envoyer();
        envoi.envoyer();
        verify(sms, times(1)).envoyer("+22370000000", "Ecole Test : Troisieme message.");
    }

    @Test
    void unParentReconnuObtientUneReponse_etPeutToutArreter() throws Exception {
        regler(false, numeroWhatsapp, null);
        String secretaire = compte("SECRETARIAT", "Awa", "Keïta");
        jdbc.update("INSERT INTO absence (id, eleve_id, date, type, statut_justification, saisi_par_utilisateur_id, date_saisie, etablissement_id) SELECT gen_random_uuid(), ?::uuid, CURRENT_DATE - 3, 'ABSENCE', 'NON_JUSTIFIE', id, now(), etablissement_id FROM utilisateur WHERE login = ?", binta, direction);
        recevoir(message("absences"), "cle-de-test");
        assertThat(derniereReponse()).contains("répondez d'abord OUI");
        recevoir(message("OUI"), "cle-de-test");
        recevoir(message("Absences"), "cle-de-test");
        assertThat(derniereReponse()).contains("Binta T. : à justifier, ").doesNotContain("aucune");
        recevoir(message("solde"), "cle-de-test");
        assertThat(derniereReponse()).contains("aucun enfant");
        recevoir(message("bulletin"), "cle-de-test");
        assertThat(derniereReponse()).contains("pas encore de bulletin");
        recevoir(message("Bonjour, ma fille est malade"), "cle-de-test");
        assertThat(messages(secretaire)).anyMatch(m -> m.contains("Fanta Traoré") && m.contains("ma fille est malade"));
        recevoir(message("Stop."), "cle-de-test");
        assertThat(jdbc.queryForObject("SELECT whatsapp_arret_le IS NOT NULL FROM tuteur WHERE id = ?::uuid", Boolean.class, tuteur)).isTrue();

        assertThat(texte(200, HttpMethod.GET, "/api/public/whatsapp?hub.mode=subscribe&hub.verify_token=mot-de-test&hub.challenge=1234", null, null)).isEqualTo("1234");
        appel(403, HttpMethod.GET, "/api/public/whatsapp?hub.mode=subscribe&hub.verify_token=autre&hub.challenge=1234", null, null);
    }

    @Test
    void troisSmsDeSuiteRefusesSignalentLeNumero_etLeChangementLeLibere() throws Exception {
        String autre = parent(eleve(classe, "Diarra", "Ali", "M"));
        jdbc.update("UPDATE tuteur t SET telephone = '71111111' FROM utilisateur u WHERE u.id = t.utilisateur_id AND u.login = ?", autre);
        when(sms.envoyer(eq("+22370000000"), any())).thenReturn(false);
        for (int i = 0; i < 3; i++) {
            corps(200, HttpMethod.POST, "/api/messages-ecole/annonces", direction, annonce("CLASSE", classe, "Info", "Message " + i));
            for (int essai = 0; essai < 3; essai++) {
                jdbc.update("UPDATE message_famille SET prevu_le = now()::timestamp - interval '1 minute' WHERE statut = 'EN_ATTENTE'");
                envoi.envoyer();
            }
        }
        JsonNode numeros = corps(200, HttpMethod.GET, "/api/messages-ecole/numeros", direction, null);
        assertThat(numeros).hasSize(1);
        assertThat(numeros.get(0).get("enfants").get(0).get("nom").asText()).isEqualTo("Binta Traoré");
        assertThat(corps(200, HttpMethod.POST, "/api/messages-ecole/annonces/estimation", direction, annonce("CLASSE", classe, "x", "x")).get("canaux").get("SMS").asInt()).isEqualTo(1);
        appel(204, HttpMethod.POST, "/api/messages-ecole/numeros/" + tuteur + "/bon", direction, null);
        assertThat(corps(200, HttpMethod.GET, "/api/messages-ecole/numeros", direction, null)).isEmpty();
    }

    @Test
    void laDirectionChoisitSesMotsEtSesVoix() throws Exception {
        assertThat(texte(409, HttpMethod.PUT, "/api/reglage-messages/modeles/ABSENCE", direction, Map.of("texte", "{prenom} est absent"))).contains("{prenom}").contains("{enfant}");
        appel(204, HttpMethod.PUT, "/api/reglage-messages/modeles/ABSENCE", direction, Map.of("texte", "{enfant} n'est pas venu(e) {jour}."));
        JsonNode absence = corps(200, HttpMethod.GET, "/api/reglage-messages/modeles", direction, null).get(0);
        assertThat(absence.get("texteMeta").asText()).isEqualTo("Message de {{1}} : {{2}} n'est pas venu(e) {{3}}. Merci.");
        assertThat(absence.get("exemple").asText()).isEqualTo("Ecole Test : Awa T. n'est pas venu(e) lundi 11/10 matin.");

        assertThat(voix("ABSENCE", "Bambara", "pas un son".getBytes())).isEqualTo(409);
        assertThat(voix("ABSENCE", "Bambara", "ID3 un son".getBytes())).isEqualTo(204);
        jdbc.update("UPDATE tuteur SET langue = 'Bambara' WHERE id = ?::uuid", tuteur);
        assertThat(corps(200, HttpMethod.GET, "/api/espace-eleve/messages", mere, null).get("vocaux").get(0).asText()).isEqualTo("ABSENCE");
        assertThat(appel(200, HttpMethod.GET, "/api/espace-eleve/messages/voix/ABSENCE", mere, null).getContentType()).isEqualTo("audio/mpeg");
        appel(403, HttpMethod.GET, "/api/reglage-messages/modeles", compte("SECRETARIAT", "Awa", "Keïta"), null);
    }

    @Test
    void unRendezVousSePropose_seReporte_puisSeConfirme() throws Exception {
        String demain = LocalDate.now().plusDays(1) + "T10:00:00", apres = LocalDate.now().plusDays(3) + "T09:30:00";
        corps(200, HttpMethod.POST, "/api/rendez-vous", direction, Map.of("eleveId", binta, "type", "CONVOCATION", "dateHeure", demain, "objet", "Retards répétés"));
        assertThat(messages(mere)).hasSize(1).first().asString().contains("La direction souhaite vous rencontrer au sujet de Binta T. le").contains("10h00").contains("20220000");
        JsonNode r = corps(200, HttpMethod.GET, "/api/espace-eleve/rendez-vous", mere, null).get(0);
        corps(200, HttpMethod.POST, "/api/espace-eleve/rendez-vous/" + r.get("id").asText() + "/reponse", mere, Map.of("accepte", false, "reponse", "Je travaille ce jour-là"));
        appel(403, HttpMethod.POST, "/api/espace-eleve/rendez-vous/" + r.get("id").asText() + "/reponse", parent(eleve(classe, "Diarra", "Ali", "M")), Map.of("accepte", true));
        assertThat(messages(direction)).anyMatch(m -> m.contains("Je travaille ce jour-là"));
        assertThat(corps(200, HttpMethod.POST, "/api/rendez-vous/" + r.get("id").asText(), direction, Map.of("dateHeure", apres)).get("statut").asText()).isEqualTo("PROPOSE");
        corps(200, HttpMethod.POST, "/api/espace-eleve/rendez-vous/" + r.get("id").asText() + "/reponse", mere, Map.of("accepte", true));
        assertThat(texte(409, HttpMethod.POST, "/api/rendez-vous/" + r.get("id").asText(), direction, Map.of("statut", "HONORE"))).contains("pas encore eu lieu");

        JsonNode demande = corps(200, HttpMethod.POST, "/api/espace-eleve/rendez-vous", mere, Map.of("eleveId", binta, "dateHeure", apres, "objet", "Parler des notes"));
        assertThat(demande.get("demandeParParent").asBoolean()).isTrue();
        assertThat(texte(409, HttpMethod.POST, "/api/espace-eleve/rendez-vous/" + demande.get("id").asText() + "/reponse", mere, Map.of("accepte", true))).contains("à l'école de confirmer");
        assertThat(corps(200, HttpMethod.POST, "/api/rendez-vous/" + demande.get("id").asText(), direction, Map.of("statut", "CONFIRME")).get("statut").asText()).isEqualTo("CONFIRME");
        assertThat(corps(200, HttpMethod.POST, "/api/rendez-vous", direction, Map.of("classeId", classe, "type", "REUNION", "dateHeure", apres, "objet", "Résultats")).get("familles").asInt()).isEqualTo(2);
    }

    @Test
    void lesMontantsNeSeLisentPasSansLeDroitDesPaiements() throws Exception {
        jdbc.update("INSERT INTO message_famille (id, etablissement_id, tuteur_id, type, canal, objet, contenu, statut, cree_le, prevu_le) VALUES (gen_random_uuid(), ?::uuid, ?::uuid, 'PAIEMENT', 'SMS', 'Paiement reçu', '15 000', 'ENVOYE', now(), now())", ecole, tuteur);
        assertThat(corps(200, HttpMethod.GET, "/api/messages-ecole", direction, null).get("content")).hasSize(1);
        assertThat(corps(200, HttpMethod.GET, "/api/messages-ecole", compte("SURVEILLANCE", "Awa", "Keïta"), null).get("content")).isEmpty();
    }

    private List<String> statuts(String canal) {
        return jdbc.queryForList("SELECT statut FROM message_famille WHERE canal = ? ORDER BY cree_le", String.class, canal);
    }

    private String derniereReponse() {
        return jdbc.queryForObject("SELECT contenu FROM message_famille WHERE type = 'REPONSE' ORDER BY cree_le DESC LIMIT 1", String.class);
    }

    private void regler(boolean essai, String numero, Integer plafond) throws Exception {
        Map<String, Object> r = new HashMap<>(Map.of("essai", essai, "smsSecoursMinutes", 60, "coutWhatsapp", 15, "coutSms", 25, "alertePct", 80));
        r.put("whatsappNumeroId", numero);
        r.put("plafond", plafond);
        corps(200, HttpMethod.PUT, "/api/reglage-messages", direction, r);
    }

    private static Map<String, Object> annonce(String portee, String cible, String titre, String message) {
        Map<String, Object> a = new HashMap<>(Map.of("portee", portee, "titre", titre, "message", message));
        a.put("cibleId", cible);
        return a;
    }

    private int voix(String type, String langue, byte[] son) throws Exception {
        return mvc.perform(multipart("/api/reglage-messages/modeles/" + type + "/voix").file(new MockMultipartFile("fichier", "voix.mp3", "audio/mpeg", son)).param("langue", langue)
                .header("Authorization", "Bearer " + jeton(direction))).andReturn().getResponse().getStatus();
    }

    private Map<String, Object> message(String texte) {
        return retour(Map.of("messages", List.of(Map.of("from", "22370000000", "id", "wamid.recu", "type", "text", "text", Map.of("body", texte)))));
    }

    private Map<String, Object> statut(String reference, String statut) {
        return retour(Map.of("statuses", List.of(Map.of("id", reference, "status", statut))));
    }

    private Map<String, Object> retour(Map<String, Object> contenu) {
        Map<String, Object> valeur = new HashMap<>(contenu);
        valeur.put("metadata", Map.of("phone_number_id", numeroWhatsapp));
        return Map.of("object", "whatsapp_business_account", "entry", List.of(Map.of("changes", List.of(Map.of("field", "messages", "value", valeur)))));
    }

    private int recevoir(Map<String, Object> contenu, String cle) throws Exception {
        byte[] corps = json.writeValueAsBytes(contenu);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(cle.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return mvc.perform(post("/api/public/whatsapp").contentType("application/json").content(corps).header("X-Hub-Signature-256", "sha256=" + HexFormat.of().formatHex(mac.doFinal(corps))))
                .andReturn().getResponse().getStatus();
    }
}
