package com.gestionscolaire.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Passerelle SMS générique par HTTP POST, adaptable à la plupart des fournisseurs
 * (Orange SMS API, Twilio, etc.) en ajustant le corps de la requête envoyé au
 * fournisseur choisi. Configurée via app.sms.api-url / app.sms.api-key (env
 * SMS_API_URL / SMS_API_KEY) ; si non configurée, échoue proprement (log +
 * statut ECHEC en base) plutôt que de simuler un envoi qui n'a pas eu lieu.
 */
@Component
@Slf4j
public class HttpSmsGateway implements SmsGateway {

    private final RestTemplate restTemplate;

    @Value("${app.sms.api-url}")
    private String apiUrl;

    @Value("${app.sms.api-key}")
    private String apiKey;

    @Value("${app.sms.sender}")
    private String sender;

    public HttpSmsGateway(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public boolean envoyer(String telephone, String message) {
        if (apiUrl == null || apiUrl.isBlank()) {
            log.warn("Passerelle SMS non configurée (app.sms.api-url manquant) : SMS à {} non envoyé.", telephone);
            return false;
        }
        if (telephone == null || telephone.isBlank()) {
            log.warn("Envoi SMS ignoré : numéro de téléphone vide.");
            return false;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(apiKey);
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);

            // Corps générique {to, from, message} - à adapter au format exact
            // exigé par le fournisseur SMS retenu (voir sa documentation).
            Map<String, String> corps = Map.of(
                    "to", telephone,
                    "from", sender,
                    "message", message
            );

            HttpEntity<Map<String, String>> requete = new HttpEntity<>(corps, headers);
            ResponseEntity<String> reponse = restTemplate.postForEntity(apiUrl, requete, String.class);
            return reponse.getStatusCode() == HttpStatus.OK || reponse.getStatusCode() == HttpStatus.ACCEPTED;
        } catch (Exception e) {
            log.error("Échec de l'envoi du SMS à {} : {}", telephone, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean estConfiguree() {
        return apiUrl != null && !apiUrl.isBlank();
    }
}
