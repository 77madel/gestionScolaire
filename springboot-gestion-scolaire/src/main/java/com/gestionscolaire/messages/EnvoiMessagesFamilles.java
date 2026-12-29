package com.gestionscolaire.messages;

import com.gestionscolaire.bulletins.ImpressionBulletins;
import com.gestionscolaire.gateway.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Fait partir les messages en attente : trois essais, une limite de dépense par mois, et un SMS quand WhatsApp ne passe pas (COM-07). */
@Slf4j
@Component
@RequiredArgsConstructor
public class EnvoiMessagesFamilles {

    private static final int ESSAIS = 3, LOT = 200, SMS_GROUPES = 3;
    /** Les autres tâches planifiées attendent leur tour. */
    private static final Duration DUREE = Duration.ofSeconds(40);

    private final MessageFamilleRepository repository;
    private final ReglageMessageEcoleRepository reglageRepository;
    private final MessagesFamilles messages;
    private final NotificationInterneService notifications;
    private final SmsGateway sms;
    private final EmailGateway email;
    private final WhatsAppGateway whatsapp;
    private final ImpressionBulletins bulletins;
    private final TransactionTemplate transaction;

    @Scheduled(initialDelayString = "${app.messages.depart:PT1M}", fixedDelayString = "PT15S")
    public void envoyer() {
        Instant fin = Instant.now().plus(DUREE);
        for (UUID ecole : repository.ecolesEnAttente(LocalDateTime.now())) {
            TenantContext.set(ecole);
            try {
                for (UUID id : repository.enAttente(ecole, LocalDateTime.now(), Limit.of(LOT))) {
                    if (Instant.now().isAfter(fin)) {
                        return;
                    }
                    try {
                        transaction.executeWithoutResult(t -> repository.prendre(id).ifPresent(this::traiter));
                    } catch (RuntimeException e) {
                        log.error("Message {} non traité", id, e);
                    }
                }
            } finally {
                TenantContext.clear();
            }
        }
    }

    /** Un message WhatsApp qui n'arrive pas dans le délai choisi par l'école est remplacé par un SMS. */
    @Scheduled(initialDelayString = "${app.messages.depart:PT1M}", fixedDelayString = "PT5M")
    public void secourir() {
        for (ReglageMessageEcole r : reglageRepository.findAll()) {
            if (r.getWhatsappNumeroId() == null || r.isEssai()) {
                continue;
            }
            TenantContext.set(r.getEtablissementId());
            try {
                transaction.executeWithoutResult(t -> repository.nonArrives(r.getEtablissementId(), LocalDateTime.now().minusDays(1), LocalDateTime.now().minusMinutes(r.getSmsSecoursMinutes()))
                        .forEach(m -> remplacer(m, r)));
            } catch (RuntimeException e) {
                log.error("SMS de secours de l'école {}", r.getEtablissementId(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void traiter(MessageFamille m) {
        ReglageMessageEcole r = messages.reglage();
        switch (m.getCanal()) {
            case SMS -> parSms(m, r);
            case WHATSAPP -> parWhatsapp(m, r);
            default -> conclure(m, r, email.envoyer(m.getAdresse(), m.getObjet(), m.getContenu()), email.estConfiguree(), "L'envoi d'e-mails");
        }
        if (m.getType() == TypeMessageFamille.CODE && m.getStatut() != StatutMessageFamille.EN_ATTENTE) {
            m.setContenu("Code à usage unique");
        }
    }

    private void parSms(MessageFamille m, ReglageMessageEcole r) {
        List<MessageFamille> groupe = new ArrayList<>(List.of(m));
        String texte = m.getContenu();
        if (m.getTuteur() != null && m.getTentatives() == 0 && m.getType() != TypeMessageFamille.CODE) {
            String ecole = messages.ecole().nom() + " : ";
            for (MessageFamille autre : repository.aGrouper(m.getTuteur().getId(), m.getAdresse(), m.getId(), LocalDateTime.now())) {
                boolean pareil = groupe.stream().anyMatch(g -> g.getContenu().equals(autre.getContenu()));
                String ensemble = pareil ? texte : texte + " " + (autre.getContenu().startsWith(ecole) ? majuscule(autre.getContenu().substring(ecole.length())) : autre.getContenu());
                int segments = TexteSms.segments(ensemble);
                if (pareil || segments <= SMS_GROUPES && segments <= TexteSms.segments(texte) + TexteSms.segments(autre.getContenu())) {
                    texte = ensemble;
                    groupe.add(autre);
                }
            }
        }
        BigDecimal cout = MessagesFamilles.coutSms(r, texte);
        if (depasse(r, cout)) {
            groupe.forEach(g -> arreter(g, r));
            return;
        }
        boolean parti = sms.envoyer(Telephone.international(m.getAdresse()), TexteSms.sansAccent(texte));
        for (MessageFamille g : groupe) {
            g.setCout(parti && g == m ? cout : BigDecimal.ZERO);
            conclure(g, r, parti, sms.estConfiguree(), "L'envoi de SMS");
        }
        if (parti) {
            alerterSiProche(r);
        } else if (m.getStatut() == StatutMessageFamille.ECHEC) {
            verifierLeNumero(m);
        }
    }

    private static String majuscule(String texte) {
        return Character.toUpperCase(texte.charAt(0)) + texte.substring(1);
    }

    private void parWhatsapp(MessageFamille m, ReglageMessageEcole r) {
        boolean modele = m.getVariables() != null;
        BigDecimal cout = modele ? r.getCoutWhatsapp() : BigDecimal.ZERO;
        if (modele && depasse(r, cout)) {
            arreter(m, r);
            return;
        }
        String nom = modele ? messages.ecole().whatsapp(m.getType()) : null;
        if (!messages.whatsappPret(r) || modele && nom == null) {
            echouer(m, r, "WhatsApp n'est plus réglé pour ce message.");
            return;
        }
        WhatsAppGateway.Document document = null;
        if (m.getBulletinId() != null && (m.getType() == TypeMessageFamille.BULLETIN || !modele)) {
            document = bulletins.piece(m.getBulletinId()).orElse(null);
            if (document == null) {
                echouer(m, r, "Ce bulletin a été remplacé par une version corrigée.");
                return;
            }
        }
        String numero = Telephone.international(m.getAdresse()), numeroId = r.getWhatsappNumeroId();
        List<String> valeurs = !modele ? List.of() : m.getType() == TypeMessageFamille.ACCORD ? List.of(m.getVariables()) : List.of(m.getVariables().split("\n"));
        WhatsAppGateway.Resultat resultat = modele ? document == null ? whatsapp.envoyerModele(numeroId, numero, nom, valeurs) : whatsapp.envoyerModeleEtDocument(numeroId, numero, nom, valeurs, document)
                : document == null ? whatsapp.envoyerTexte(numeroId, numero, m.getContenu()) : whatsapp.envoyerDocument(numeroId, numero, m.getContenu(), document);
        if (resultat.sansWhatsapp() && m.getTuteur() != null) {
            // Les prochains messages prendront un autre chemin.
            m.getTuteur().setWhatsappAccordLe(null);
        }
        m.setReference(resultat.reference());
        if (resultat.definitif()) {
            echouer(m, r, resultat.erreur());
            return;
        }
        m.setCout(resultat.reference() == null ? BigDecimal.ZERO : cout);
        conclure(m, r, resultat.reference() != null, true, "WhatsApp");
        alerterSiProche(r);
    }

    private void conclure(MessageFamille m, ReglageMessageEcole r, boolean parti, boolean configure, String service) {
        m.setTentatives(m.getTentatives() + 1);
        if (parti) {
            m.setStatut(StatutMessageFamille.ENVOYE);
            m.setEnvoyeLe(LocalDateTime.now());
            m.setErreur(null);
        } else if (!configure) {
            echouer(m, r, service + " n'est pas réglé sur le serveur.");
        } else if (m.getTentatives() >= ESSAIS) {
            echouer(m, r, "Refusé ou sans réponse, " + ESSAIS + " fois.");
        } else {
            m.setErreur("Refusé ou sans réponse : nouvel essai prévu.");
            m.setPrevuLe(LocalDateTime.now().plusMinutes(10L * m.getTentatives()));
        }
    }

    void echouer(MessageFamille m, ReglageMessageEcole r, String erreur) {
        m.setStatut(StatutMessageFamille.ECHEC);
        m.setErreur(erreur);
        m.setCout(BigDecimal.ZERO);
        remplacer(m, r);
    }

    private void arreter(MessageFamille m, ReglageMessageEcole r) {
        m.setStatut(StatutMessageFamille.PLAFOND);
        m.setErreur("La limite de " + r.getPlafond() + " F CFA par mois est atteinte.");
        remplacer(m, r);
    }

    /** WhatsApp vers SMS, puis e-mail ; un message arrêté par la limite ne prend que l'e-mail, qui ne coûte rien. */
    private void remplacer(MessageFamille m, ReglageMessageEcole r) {
        Tuteur t = m.getTuteur();
        if (t == null || m.getCanal() == CanalMessageFamille.EMAIL || m.getType() == TypeMessageFamille.ACCORD || m.getType() == TypeMessageFamille.REPONSE || repository.existsByOrigineId(m.getId())) {
            return;
        }
        boolean parSms = m.getCanal() == CanalMessageFamille.WHATSAPP && m.getStatut() != StatutMessageFamille.PLAFOND && messages.smsPossible(r, t);
        if (parSms || t.getEmail() != null && !t.getEmail().isBlank() && email.estConfiguree()) {
            repository.save(MessageFamille.builder().tuteur(t).eleve(m.getEleve()).annonceId(m.getAnnonceId()).bulletinId(m.getBulletinId()).type(m.getType()).objet(m.getObjet()).contenu(m.getContenu())
                    .canal(parSms ? CanalMessageFamille.SMS : CanalMessageFamille.EMAIL).adresse(parSms ? t.getTelephone() : t.getEmail()).statut(StatutMessageFamille.EN_ATTENTE)
                    .creeLe(LocalDateTime.now()).prevuLe(LocalDateTime.now()).origineId(m.getId()).build());
        }
    }

    /** Trois SMS de suite sans succès, alors que d'autres passent : c'est le numéro (COM-09). */
    private void verifierLeNumero(MessageFamille m) {
        Tuteur t = m.getTuteur();
        if (t == null || t.getInjoignableLe() != null) {
            return;
        }
        repository.flush();
        List<StatutMessageFamille> derniers = repository.derniersSms(t.getId(), m.getAdresse(), Limit.of(ESSAIS));
        if (derniers.size() == ESSAIS && derniers.stream().allMatch(s -> s == StatutMessageFamille.ECHEC)
                && repository.existsByEtablissementIdAndCanalAndStatutAndEnvoyeLeAfter(m.getEtablissementId(), CanalMessageFamille.SMS, StatutMessageFamille.ENVOYE, LocalDateTime.now().minusDays(1))) {
            t.setInjoignableLe(LocalDateTime.now());
            t.setInjoignableMotif(ESSAIS + " SMS de suite ne sont pas partis vers ce numéro.");
        }
    }

    private boolean depasse(ReglageMessageEcole r, BigDecimal cout) {
        return r.getPlafond() != null && depense(r).add(cout).compareTo(BigDecimal.valueOf(r.getPlafond())) > 0;
    }

    private BigDecimal depense(ReglageMessageEcole r) {
        return repository.depense(r.getEtablissementId(), LocalDate.now().withDayOfMonth(1).atStartOfDay());
    }

    /** Une fois par mois, avant que la limite n'arrête les messages. */
    private void alerterSiProche(ReglageMessageEcole r) {
        LocalDate mois = LocalDate.now().withDayOfMonth(1);
        if (r.getPlafond() == null || mois.equals(r.getAlerteLe())) {
            return;
        }
        repository.flush();
        BigDecimal depense = depense(r);
        if (depense.multiply(BigDecimal.valueOf(100)).compareTo(BigDecimal.valueOf((long) r.getPlafond() * r.getAlertePct())) >= 0) {
            notifications.signalerALaDirection("Budget des messages bientôt atteint", depense.stripTrailingZeros().toPlainString() + " F CFA dépensés ce mois-ci sur " + r.getPlafond()
                    + ". Au-delà, les SMS et WhatsApp s'arrêtent jusqu'au mois prochain, sauf si vous relevez la limite.", "/ecole/messages/reglages");
            r.setAlerteLe(mois);
            reglageRepository.save(r);
        }
    }
}
