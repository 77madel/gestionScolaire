package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.MessageEnvoye;
import com.gestionscolaire.universite.model.ReglageMessage;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.repository.MessageEnvoyeRepository;
import com.gestionscolaire.universite.repository.ReglageMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Envoie les courriels et les SMS en attente, garde le résultat de chacun et respecte la limite de SMS (EF-POR-06, EF-POR-08). */
@Slf4j
@Component
@RequiredArgsConstructor
public class EnvoiMessages {

    private static final int ESSAIS = 3;
    private static final int LOT = 200;
    /** Les autres tâches planifiées attendent leur tour. */
    private static final Duration DUREE = Duration.ofSeconds(40);

    private final MessageEnvoyeRepository messageRepository;
    private final ReglageMessageRepository reglageRepository;
    private final EmailGateway emailGateway;
    private final SmsGateway smsGateway;
    private final AlertePresence alerte;
    private final ContexteUniversite contexte;
    private final TransactionTemplate transaction;

    @Scheduled(initialDelayString = "${app.messages.depart:PT1M}", fixedDelayString = "PT15S")
    public void envoyer() {
        Instant fin = Instant.now().plus(DUREE);
        for (UUID etablissement : messageRepository.etablissementsEnAttente(LocalDateTime.now())) {
            TenantContext.set(etablissement);
            try {
                for (UUID id : messageRepository.enAttente(etablissement, LocalDateTime.now(), Limit.of(LOT))) {
                    if (Instant.now().isAfter(fin)) {
                        return;
                    }
                    essayer(id);
                }
            } finally {
                TenantContext.clear();
            }
        }
    }

    @Scheduled(cron = "0 40 3 * * *")
    public void oublierLesCodes() {
        transaction.executeWithoutResult(t -> messageRepository.oublierLesCodes(LocalDateTime.now().minusDays(7)));
    }

    /** Un message par transaction : l'échec de l'un n'annule pas la preuve d'envoi des autres. */
    private void essayer(UUID id) {
        try {
            transaction.executeWithoutResult(t -> messageRepository.prendre(id).ifPresent(this::envoyer));
        } catch (RuntimeException e) {
            log.error("Message {} non traité", id, e);
        }
    }

    private void envoyer(MessageEnvoye m) {
        boolean sms = m.getCanal() == CanalMessage.SMS;
        if (sms && !tientDansLaLimite(m)) {
            return;
        }
        String contenu = m.getSecret() == null ? m.getContenu() : m.getContenu().replace(MessageEnvoye.CODE, m.getSecret());
        boolean parti = sms ? smsGateway.envoyer(Telephone.international(m.getAdresse()), contenu) : emailGateway.envoyer(m.getAdresse(), m.getObjet(), contenu);
        m.setTentatives(m.getTentatives() + 1);
        if (parti) {
            m.setStatut(StatutMessage.ENVOYE);
            m.setEnvoyeLe(LocalDateTime.now());
            m.setProchainLe(null);
            m.setErreur(null);
            m.setSecret(null);
        } else if (!(sms ? smsGateway.estConfiguree() : emailGateway.estConfiguree())) {
            echouer(m, StatutMessage.ECHEC, "L'envoi de " + (sms ? "SMS" : "courriels") + " n'est pas configuré sur le serveur.");
        } else if (m.getTentatives() >= ESSAIS) {
            echouer(m, StatutMessage.ECHEC, "Le service d'envoi a refusé le message ou n'a pas répondu, " + ESSAIS + " fois.");
        } else {
            m.setErreur("Le service d'envoi a refusé le message ou n'a pas répondu : nouvel essai prévu.");
            m.setProchainLe(LocalDateTime.now().plusMinutes(10L * m.getTentatives()));
        }
        messageRepository.save(m);
        if (parti && sms) {
            alerterSiProche();
        }
    }

    private boolean tientDansLaLimite(MessageEnvoye m) {
        contexte.verrouiller("SMS");
        ReglageMessage reglage = reglageRepository.findById(m.getEtablissementId()).orElse(null);
        if (reglage == null || reglage.getSmsPlafond() == null || envoyesCeMois() + m.getSegments() <= reglage.getSmsPlafond()) {
            return true;
        }
        echouer(m, StatutMessage.PLAFOND, "La limite de " + reglage.getSmsPlafond() + " SMS par mois est atteinte.");
        messageRepository.save(m);
        return false;
    }

    private static void echouer(MessageEnvoye m, StatutMessage statut, String erreur) {
        m.setStatut(statut);
        m.setErreur(erreur);
        m.setProchainLe(null);
    }

    /** Une fois par mois, avant que la limite n'arrête les SMS. */
    private void alerterSiProche() {
        LocalDate mois = LocalDate.now().withDayOfMonth(1);
        ReglageMessage reglage = reglageRepository.findById(TenantContext.get()).orElse(null);
        if (reglage == null || reglage.getSmsPlafond() == null || mois.equals(reglage.getAlerteLe())) {
            return;
        }
        long envoyes = envoyesCeMois();
        if (envoyes * 100 >= (long) reglage.getSmsPlafond() * reglage.getSmsAlerte()) {
            alerte.prevenirPourInfo(Role.ADMINISTRATEUR, "Limite de SMS bientôt atteinte", envoyes + " SMS envoyés ce mois-ci sur " + reglage.getSmsPlafond()
                    + ". Au-delà, les SMS ne partent plus jusqu'au mois prochain, sauf si vous relevez la limite.", "/universite/reglages-messages");
            reglage.setAlerteLe(mois);
            reglageRepository.save(reglage);
        }
    }

    private long envoyesCeMois() {
        return messageRepository.smsEnvoyes(TenantContext.get(), LocalDate.now().withDayOfMonth(1).atStartOfDay());
    }
}
