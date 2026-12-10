package com.gestionscolaire.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Map;

@Component
@Primary
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "gas")
public class AppsScriptEmailGateway implements EmailGateway {   // même interface que JavaMailEmailGateway

    private final RestClient client = RestClient.create();
    private final String url;
    private final String token;

    public AppsScriptEmailGateway(@Value("${app.mail.gas-url}") String url,
                                  @Value("${app.mail.gas-token}") String token) {
        this.url = url.trim();
        this.token = token.trim();
    }
    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(AppsScriptEmailGateway.class);

    @Override
    public boolean envoyer(String destinataire, String sujet, String contenu) {   // adapte à ta signature
       try{
           client.post().uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "token", token,
                        "to", destinataire,
                        "subject", sujet,
                        "html", contenu))
                .retrieve()
                .toBodilessEntity();
        return true;
       } catch (Exception e) {
           log.error("Échec de l'envoi de l'e-mail à {} via Apps Script : {}", destinataire, e.getMessage());
           return false;
       }

    }
}