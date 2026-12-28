package com.gestionscolaire.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

/**
 * Envoi d'e-mails via une application web Google Apps Script (HTTPS, port 443).
 * Utilisé quand le SMTP est bloqué par l'hébergeur (ex. Render offre gratuite).
 *
 * Fonctionnement de Google : le POST sur /exec exécute le script (l'e-mail part),
 * puis Google répond par une redirection 302 vers l'URL qui contient le résultat JSON.
 * Cette URL doit être lue en GET : on ne laisse donc pas le client suivre la
 * redirection automatiquement (il la rejouerait mal et Google renverrait 403).
 */
@Component
@Primary
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "gas")
public class AppsScriptEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(AppsScriptEmailGateway.class);

    private final RestClient client;
    private final String url;
    private final String token;

    public AppsScriptEmailGateway(@Value("${app.mail.gas-url}") String url,
                                  @Value("${app.mail.gas-token}") String token) {
        this.url = url == null ? "" : url.trim();
        this.token = token == null ? "" : token.trim();

        HttpClient httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(30));

        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean envoyer(String destinataire, String sujet, String contenu) {
        if (url.isEmpty() || token.isEmpty()) {
            log.error("Envoi impossible à {} : GAS_URL ou GAS_TOKEN non configuré", destinataire);
            return false;
        }
        try {
            // 1. POST : exécute le script (l'e-mail est envoyé à ce moment-là)
            ResponseEntity<String> reponse = client.post().uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "token", token,
                            "to", destinataire,
                            "subject", sujet,
                            "html", contenu.contains("<") ? contenu : contenu.replace("\n", "<br>")))
                    .retrieve()
                    .onStatus(status -> status.is3xxRedirection(), (req, res) -> { })
                    .toEntity(String.class);

            String resultat = reponse.getBody();

            // 2. Redirection 302 : lire le résultat JSON en GET
            if (reponse.getStatusCode().is3xxRedirection()) {
                URI location = reponse.getHeaders().getLocation();
                if (location == null) {
                    log.error("Apps Script : redirection sans adresse pour l'e-mail à {}", destinataire);
                    return false;
                }
                resultat = client.get().uri(location).retrieve().body(String.class);
            }

            if (resultat != null && resultat.replace(" ", "").contains("\"ok\":true")) {
                log.info("E-mail envoyé à {} via Apps Script", destinataire);
                return true;
            }
            log.error("Apps Script a refusé l'envoi à {} : {}", destinataire, resultat);
            return false;

        } catch (Exception e) {
            log.error("Échec de l'envoi de l'e-mail à {} via Apps Script : {}", destinataire, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean estConfiguree() {
        return !url.isEmpty() && !token.isEmpty();
    }
}
