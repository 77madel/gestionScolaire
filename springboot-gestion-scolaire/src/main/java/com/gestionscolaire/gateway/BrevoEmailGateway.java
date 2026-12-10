package com.gestionscolaire.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

@Component
@Primary
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "brevo")
public class BrevoEmailGateway implements EmailGateway {   // même interface que JavaMailEmailGateway

    private final RestClient client = RestClient.create("https://api.brevo.com/v3");
    private final String apiKey;
    private final String from;

    public BrevoEmailGateway(@Value("${app.mail.brevo-api-key}") String apiKey,
                             @Value("${app.mail.from}") String from) {
        this.apiKey = apiKey;
        this.from = from;
    }

    @Override
    public boolean envoyer(String destinataire, String sujet, String contenu) {   // adapte à ta signature
        client.post().uri("/smtp/email")
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "sender", Map.of("email", from, "name", "Gestion scolaire"),
                        "to", List.of(Map.of("email", destinataire)),
                        "subject", sujet,
                        "htmlContent", contenu))
                .retrieve()
                .toBodilessEntity();
        return false;
    }
}