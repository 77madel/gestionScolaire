package com.gestionscolaire.gateway;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Envoi réel par SMTP via Spring Mail. Fonctionne avec n'importe quel serveur SMTP
 * (Gmail, SendGrid, Mailgun...) une fois spring.mail.* configuré (variables d'env
 * MAIL_HOST/MAIL_USERNAME/MAIL_PASSWORD). Sans configuration, l'envoi échoue
 * proprement (retourne false) plutôt que de planter l'application.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JavaMailEmailGateway implements EmailGateway {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String from;

    @Value("${spring.mail.username:}")
    private String utilisateur;

    @Override
    public boolean envoyer(String destinataire, String sujet, String contenu) {
        if (destinataire == null || destinataire.isBlank()) {
            log.warn("Envoi e-mail ignoré : destinataire vide.");
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(from);
            helper.setTo(destinataire);
            helper.setSubject(sujet);
            helper.setText(contenu, false);
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            log.error("Échec de l'envoi de l'e-mail à {} : {}", destinataire, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean estConfiguree() {
        return utilisateur != null && !utilisateur.isBlank();
    }
}
