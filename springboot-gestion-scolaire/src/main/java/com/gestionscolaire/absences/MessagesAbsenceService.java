package com.gestionscolaire.absences;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.messages.MessagesFamilles.Message;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Message à la famille après le délai de correction, une fois par élève et par demi-journée. Une absence corrigée ou justifiée avant l'envoi
 * l'annule ; une absence d'un autre jour attend l'accord de la surveillance (règles 8 et 9, AUT-06).
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class MessagesAbsenceService {

    static final String LIEN = "/espace-eleve/absences";
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE dd/MM", Locale.FRENCH);

    private final MessageAbsenceRepository repository;
    private final AbsenceRepository absenceRepository;
    private final TuteurRepository tuteurRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageAbsenceService reglages;
    private final JoursNonTravaillesService calendrier;
    private final NotificationInterneService notifications;
    private final MessagesFamilles messagesFamilles;
    private final AuteurCourant auteur;
    private final TransactionTemplate transaction;

    /** Remet les messages de l'élève en accord avec ses absences de ce jour. */
    public void suivre(Eleve eleve, LocalDate jour) {
        absenceRepository.flush();
        ReglageAbsence reglage = reglages.courant();
        List<MessageAbsence> messages = repository.findByEleveIdAndDateAndStatutNot(eleve.getId(), jour, StatutMessageAbsence.ANNULE);
        for (DemiJournee demi : DemiJournee.values()) {
            suivre(eleve, jour, demi, aDire(eleve, jour, demi, reglage),
                    messages.stream().filter(m -> m.getDemiJournee() == demi).toList(), reglage);
        }
    }

    private void suivre(Eleve eleve, LocalDate jour, DemiJournee demi, Absence absence, List<MessageAbsence> messages, ReglageAbsence reglage) {
        if (messages.stream().anyMatch(m -> m.getStatut() == StatutMessageAbsence.ENVOYE || m.getStatut() == StatutMessageAbsence.ECHEC)) {
            return;
        }
        if (absence == null) {
            messages.forEach(m -> m.setStatut(StatutMessageAbsence.ANNULE));
            return;
        }
        if (messages.isEmpty() && (!reglage.isMessagesActifs() || calendrier.ferme(jour).isPresent())) {
            return;
        }
        String texte = messagesFamilles.texte(type(absence), valeurs(eleve, absence, demi));
        if (!messages.isEmpty()) {
            messages.forEach(m -> m.setContenu(texte));
            return;
        }
        boolean memeJour = jour.equals(LocalDate.now());
        for (Tuteur t : tuteurRepository.findPourAlertes(eleve.getId())) {
            repository.save(MessageAbsence.builder().tuteur(t).eleve(eleve).date(jour).demiJournee(demi).contenu(texte).prevuLe(LocalDateTime.now().plusMinutes(reglage.getDelaiCorrection()))
                    .statut(memeJour ? StatutMessageAbsence.EN_ATTENTE : StatutMessageAbsence.A_VALIDER).build());
        }
    }

    /** Le fait le plus grave de la demi-journée, s'il reste à expliquer. */
    private Absence aDire(Eleve eleve, LocalDate jour, DemiJournee demi, ReglageAbsence reglage) {
        return absenceRepository.findByEleveIdAndDate(eleve.getId(), jour).stream().filter(a -> demi(a) == demi && a.getStatutJustification() == StatutJustification.NON_JUSTIFIE
                && (a.getType() == TypeAbsence.ABSENCE || a.getType() == TypeAbsence.RETARD && reglage.isMessagesRetard())).min(Comparator.comparing(Absence::getType)).orElse(null);
    }

    /** Une absence sans précision vaut pour la journée : elle compte avec le matin. */
    private static DemiJournee demi(Absence a) {
        return a.getDemiJournee() == null ? DemiJournee.MATIN : a.getDemiJournee();
    }

    private static TypeMessageFamille type(Absence a) {
        return a.getType() == TypeAbsence.ABSENCE ? TypeMessageFamille.ABSENCE : TypeMessageFamille.RETARD;
    }

    private Map<String, String> valeurs(Eleve eleve, Absence a, DemiJournee demi) {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        String classe = annee == null ? "-" : inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId()).map(i -> i.getClasse().getNom()).orElse("-");
        return Map.of("enfant", eleve.getPrenom() + " " + eleve.getNom().charAt(0) + ".", "classe", classe,
                "jour", (a.getDate().equals(LocalDate.now()) ? "ce " : "le ") + JOUR.format(a.getDate()) + (a.getDemiJournee() == null ? "" : demi == DemiJournee.MATIN ? " matin" : " après-midi"),
                "retard", "en retard" + (a.getMinutesRetard() == null ? "" : " de " + a.getMinutesRetard() + " min"));
    }

    /** Envoie ce qui est arrivé à son heure. Chaque message a sa transaction : un échec n'arrête pas les autres. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void envoyerLesMessagesDus() {
        for (UUID id : repository.aEnvoyer(TenantContext.get(), LocalDateTime.now())) {
            try {
                transaction.executeWithoutResult(t -> repository.findById(id).filter(m -> m.getStatut() == StatutMessageAbsence.EN_ATTENTE).ifPresent(m -> {
                    // Un serveur arrêté pendant la nuit ne réveille pas les familles avec une absence de la veille.
                    if (m.getDate().isBefore(LocalDate.now())) {
                        m.setStatut(StatutMessageAbsence.A_VALIDER);
                    } else {
                        envoyer(m);
                    }
                }));
            } catch (RuntimeException e) {
                log.error("Message d'absence {} non envoyé", id, e);
            }
        }
    }

    /** La surveillance a relu ces messages. */
    public void decider(List<UUID> ids, boolean envoyer) {
        for (UUID id : ids) {
            MessageAbsence m = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message", id));
            if (m.getStatut() != StatutMessageAbsence.A_VALIDER) {
                continue;
            }
            if (envoyer) {
                envoyer(m);
            } else {
                m.setStatut(StatutMessageAbsence.ANNULE);
            }
        }
        auteur.tracer("MESSAGES_ABSENCE", "MessageAbsence", ids.get(0), null, ids.size() + (envoyer ? " messages envoyés" : " messages écartés"));
    }

    private void envoyer(MessageAbsence m) {
        Tuteur t = m.getTuteur();
        Eleve eleve = m.getEleve();
        boolean premier = repository.findByEleveIdAndDateAndStatutNot(eleve.getId(), m.getDate(), StatutMessageAbsence.ANNULE).stream()
                .noneMatch(x -> x.getDemiJournee() == m.getDemiJournee() && x.getStatut() == StatutMessageAbsence.ENVOYE);
        Absence absence = aDire(eleve, m.getDate(), m.getDemiJournee(), reglages.courant());
        if (absence == null) {
            m.setStatut(StatutMessageAbsence.ANNULE);
            return;
        }
        Map<String, String> valeurs = valeurs(eleve, absence, m.getDemiJournee());
        m.setContenu(messagesFamilles.texte(type(absence), valeurs));
        if (premier && eleve.getUtilisateur() != null) {
            notifications.signaler(eleve.getUtilisateur(), "Absence notée", m.getContenu(), LIEN, null);
        }
        boolean parti = messagesFamilles.envoyer(new Message(t, eleve, type(absence), "Absence de " + eleve.getPrenom(), valeurs, LIEN + "?eleveId=" + eleve.getId(), null));
        m.setStatut(parti ? StatutMessageAbsence.ENVOYE : StatutMessageAbsence.ECHEC);
        m.setEnvoyeLe(LocalDateTime.now());
        m.setErreur(parti ? null : "Aucun moyen de joindre " + t.getPrenom() + " " + t.getNom() + " : ni compte, ni SMS, ni e-mail.");
    }
}
