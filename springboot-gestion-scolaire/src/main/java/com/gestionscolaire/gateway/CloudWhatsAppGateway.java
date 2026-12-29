package com.gestionscolaire.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.*;

import java.util.*;
import java.util.function.Function;

/** WhatsApp Cloud API de Meta. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CloudWhatsAppGateway implements WhatsAppGateway {

    /** Le numéro n'existe pas sur WhatsApp ou ne peut pas recevoir ce message. */
    private static final int NON_REMIS = 131026;
    /** Trop d'envois d'un coup : on réessaie plus tard. */
    private static final Set<Integer> TROP_VITE = Set.of(4, 80007, 130429, 131048, 131056);

    private final RestTemplate restTemplate;
    private final ObjectMapper json;

    @Value("${app.whatsapp.url}")
    private String url;

    @Value("${app.whatsapp.token}")
    private String token;

    @Override
    public boolean estConfiguree() {
        return !token.isBlank();
    }

    @Override
    public Resultat envoyerModele(String numeroId, String telephone, String modele, List<String> valeurs) {
        return modele(numeroId, telephone, modele, valeurs, List.of());
    }

    private Resultat modele(String numeroId, String telephone, String modele, List<String> valeurs, List<Map<String, Object>> enTete) {
        List<Map<String, Object>> composants = new ArrayList<>(enTete);
        if (!valeurs.isEmpty()) {
            composants.add(Map.of("type", "body", "parameters", valeurs.stream().map(v -> Map.of("type", "text", "text", propre(v))).toList()));
        }
        return envoyer(numeroId, telephone, "template", Map.of("name", modele, "language", Map.of("code", "fr"), "components", composants));
    }

    @Override
    public Resultat envoyerModeleEtDocument(String numeroId, String telephone, String modele, List<String> valeurs, Document document) {
        return avecDocument(numeroId, document, id -> modele(numeroId, telephone, modele, valeurs,
                List.of(Map.of("type", "header", "parameters", List.of(Map.of("type", "document", "document", Map.of("id", id, "filename", document.nom())))))));
    }

    @Override
    public Resultat envoyerDocument(String numeroId, String telephone, String texte, Document document) {
        return avecDocument(numeroId, document, id -> envoyer(numeroId, telephone, "document", Map.of("id", id, "filename", document.nom(), "caption", texte)));
    }

    /** Le fichier est d'abord confié à WhatsApp, qui rend un numéro ; aucun lien public vers le document n'existe. */
    private Resultat avecDocument(String numeroId, Document document, Function<String, Resultat> envoi) {
        HttpHeaders partie = new HttpHeaders();
        partie.setContentType(MediaType.APPLICATION_PDF);
        MultiValueMap<String, Object> corps = new LinkedMultiValueMap<>();
        corps.add("messaging_product", "whatsapp");
        corps.add("type", MediaType.APPLICATION_PDF_VALUE);
        corps.add("file", new HttpEntity<>(new ByteArrayResource(document.contenu()) {
            @Override
            public String getFilename() {
                return document.nom();
            }
        }, partie));
        HttpHeaders entetes = new HttpHeaders();
        entetes.setBearerAuth(token);
        entetes.setContentType(MediaType.MULTIPART_FORM_DATA);
        String id;
        try {
            JsonNode reponse = restTemplate.postForObject(url + "/{numero}/media", new HttpEntity<>(corps, entetes), JsonNode.class, numeroId);
            id = reponse == null ? "" : reponse.path("id").asText();
        } catch (RestClientException e) {
            log.warn("WhatsApp n'a pas pris le document : {}", e.getMessage());
            id = "";
        }
        return id.isEmpty() ? new Resultat(null, "WhatsApp n'a pas pris le document.", false, false) : envoi.apply(id);
    }

    @Override
    public Resultat envoyerTexte(String numeroId, String telephone, String texte) {
        return envoyer(numeroId, telephone, "text", Map.of("body", texte));
    }

    /** WhatsApp refuse les retours à la ligne et les suites d'espaces dans une valeur. */
    private static String propre(String valeur) {
        return valeur.replaceAll("\\s+", " ").trim();
    }

    private Resultat envoyer(String numeroId, String telephone, String type, Map<String, ?> contenu) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setBearerAuth(token);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> corps = Map.of("messaging_product", "whatsapp", "to", telephone.replaceAll("\\D", ""), "type", type, type, contenu);
        try {
            JsonNode reponse = restTemplate.postForObject(url + "/{numero}/messages", new HttpEntity<>(corps, entetes), JsonNode.class, numeroId);
            String reference = reponse == null ? "" : reponse.path("messages").path(0).path("id").asText();
            return reference.isEmpty() ? new Resultat(null, "WhatsApp a répondu sans accepter le message.", false, false) : new Resultat(reference, null, false, false);
        } catch (HttpClientErrorException e) {
            int code = code(e);
            log.warn("WhatsApp refuse un message : statut {}, code {}", e.getStatusCode(), code);
            return new Resultat(null, code == NON_REMIS ? "Ce numéro ne reçoit pas les messages WhatsApp." : "WhatsApp refuse le message (code " + code + ").",
                    e.getStatusCode() != HttpStatus.TOO_MANY_REQUESTS && !TROP_VITE.contains(code), code == NON_REMIS);
        } catch (RestClientException e) {
            log.warn("WhatsApp ne répond pas : {}", e.getMessage());
            return new Resultat(null, "WhatsApp n'a pas répondu.", false, false);
        }
    }

    private int code(HttpClientErrorException e) {
        try {
            return json.readTree(e.getResponseBodyAsByteArray()).path("error").path("code").asInt();
        } catch (java.io.IOException illisible) {
            return 0;
        }
    }
}
