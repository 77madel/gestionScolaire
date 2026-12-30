package com.gestionscolaire.messages;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;

/** Ce que WhatsApp nous renvoie : accusés de réception et messages des familles. Chaque envoi est signé par Meta. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RetoursWhatsapp {

    private static final String SIGNATURE = "sha256=";

    private final MessageFamilleRepository repository;
    private final ReglageMessageEcoleRepository reglageRepository;
    private final TuteurRepository tuteurRepository;
    private final MessagesFamilles messages;
    private final EnvoiMessagesFamilles envoi;
    private final ReponsesWhatsapp reponses;
    private final ResponsablesMessages responsables;
    private final TransactionTemplate transaction;
    private final ObjectMapper json;

    @Value("${app.whatsapp.secret}")
    private String secret;

    @Value("${app.whatsapp.verification}")
    private String verification;

    /** Meta vérifie l'adresse une fois, avec le mot que nous avons choisi. */
    public boolean adresseReconnue(String mot) {
        return !verification.isBlank() && mot != null && memes(verification.getBytes(StandardCharsets.UTF_8), mot.getBytes(StandardCharsets.UTF_8));
    }

    /** Faux si la signature n'est pas celle de Meta. */
    public boolean recevoir(byte[] corps, String signature) {
        if (secret.isBlank() || signature == null || !signature.startsWith(SIGNATURE) || !memes((SIGNATURE + signer(corps)).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        JsonNode racine;
        try {
            racine = json.readTree(corps);
        } catch (java.io.IOException e) {
            log.warn("Retour WhatsApp illisible");
            return true;
        }
        for (JsonNode entree : racine.path("entry")) {
            for (JsonNode changement : entree.path("changes")) {
                traiter(changement.path("value"));
            }
        }
        return true;
    }

    private String signer(byte[] corps) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(corps));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean memes(byte[] a, byte[] b) {
        return MessageDigest.isEqual(a, b);
    }

    private void traiter(JsonNode valeur) {
        ReglageMessageEcole r = reglageRepository.findByWhatsappNumeroId(valeur.path("metadata").path("phone_number_id").asText("")).orElse(null);
        if (r == null) {
            return;
        }
        TenantContext.set(r.getEtablissementId());
        try {
            for (JsonNode statut : valeur.path("statuses")) {
                proteger(() -> accuser(statut, r));
            }
            for (JsonNode message : valeur.path("messages")) {
                proteger(() -> lire(message));
            }
        } finally {
            TenantContext.clear();
        }
    }

    /** Une réponse en erreur ferait renvoyer tout le lot par Meta. */
    private void proteger(Runnable action) {
        try {
            transaction.executeWithoutResult(t -> action.run());
        } catch (RuntimeException e) {
            log.error("Retour WhatsApp non traité", e);
        }
    }

    private void accuser(JsonNode statut, ReglageMessageEcole r) {
        MessageFamille m = repository.findByReference(statut.path("id").asText()).filter(x -> x.getEtablissementId().equals(r.getEtablissementId())).orElse(null);
        if (m == null) {
            return;
        }
        // Les accusés peuvent arriver dans le désordre.
        switch (statut.path("status").asText()) {
            case "delivered" -> {
                if (m.getStatut() == StatutMessageFamille.ENVOYE) {
                    m.setStatut(StatutMessageFamille.DELIVRE);
                    m.setDelivreLe(LocalDateTime.now());
                }
            }
            case "read" -> {
                m.setStatut(StatutMessageFamille.LU);
                m.setDelivreLe(m.getDelivreLe() == null ? LocalDateTime.now() : m.getDelivreLe());
            }
            case "failed" -> {
                if (m.getStatut() == StatutMessageFamille.ENVOYE) {
                    envoi.echouer(m, r, "WhatsApp n'a pas remis le message (code " + statut.path("errors").path(0).path("code").asInt() + ").");
                }
            }
            default -> {
            }
        }
    }

    private void lire(JsonNode message) {
        String numero = message.path("from").asText(""), fin = Telephone.fin(numero);
        String texte = switch (message.path("type").asText()) {
            case "text" -> message.path("text").path("body").asText("");
            case "button" -> message.path("button").path("text").asText("");
            default -> null;
        };
        if ("reaction".equals(message.path("type").asText())) {
            return;
        }
        List<Tuteur> parents = fin == null ? List.of() : tuteurRepository.findParWhatsapp(TenantContext.get(), fin);
        if (parents.isEmpty()) {
            responsables.prevenir("Message WhatsApp d'un numéro inconnu", numero + " : " + (texte == null ? "un fichier ou une photo" : court(texte)), "/ecole/messages/historique");
            return;
        }
        if (texte == null || !reponses.repondre(parents, TexteSms.sansAccent(texte).toUpperCase(Locale.ROOT).replaceAll("[^A-Z ]", " ").trim())) {
            Tuteur t = parents.get(0);
            responsables.prevenir("Message WhatsApp de " + t.getPrenom() + " " + t.getNom(), "Au " + numero + " : " + (texte == null ? "un fichier ou une photo, à regarder dans WhatsApp" : court(texte)), "/ecole/messages/historique");
            if (t.accepteWhatsapp()) {
                messages.repondre(messages.ecole(), t, "votre message est transmis au secrétariat. Pour une réponse tout de suite, écrivez SOLDE, ABSENCES ou BULLETIN.");
            }
        }
    }

    private static String court(String texte) {
        return texte.length() > 400 ? texte.substring(0, 400) + "…" : texte;
    }
}
