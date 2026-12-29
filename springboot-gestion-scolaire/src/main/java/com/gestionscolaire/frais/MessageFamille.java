package com.gestionscolaire.frais;

import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.EleveTuteur;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AdressePublique;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.text.Normalizer;
import java.util.List;
import java.util.UUID;

/** Écrit à qui paie pour l'élève, et à personne d'autre (règle 27). */
@Component
@RequiredArgsConstructor
class MessageFamille {

    private static final String LIEN = "/espace-eleve/frais";

    private final EleveTuteurRepository lienRepository;
    private final NotificationInterneService notifications;
    private final AdressePublique adresse;
    private final EmailGateway emailGateway;
    private final SmsGateway smsGateway;

    /** Le paiement est déjà enregistré : un envoi lent ou raté n'y change rien. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void confirmer(PaiementEnregistre p) {
        TenantContext.set(p.etablissementId());
        envoyer(p.eleveId(), p.titre(), p.texte());
    }

    /** Vrai si au moins un message est parti. */
    boolean envoyer(UUID eleveId, String titre, String texte) {
        String ecole = adresse.nom();
        boolean parti = false;
        for (Tuteur t : payeurs(eleveId)) {
            if (t.getUtilisateur() != null) {
                notifications.signaler(t.getUtilisateur(), titre, texte, LIEN, null);
                parti = true;
            }
            if (t.getEmail() != null && !t.getEmail().isBlank()) {
                parti |= emailGateway.envoyer(t.getEmail(), titre + " - " + ecole, texte + "\n\n" + ecole);
            }
            if (smsGateway.estConfiguree() && t.getTelephone() != null && !t.getTelephone().isBlank()) {
                parti |= smsGateway.envoyer(t.getTelephone(), sansAccent(ecole + " : " + texte));
            }
        }
        return parti;
    }

    private List<Tuteur> payeurs(UUID eleveId) {
        List<EleveTuteur> responsables = lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleveId);
        List<EleveTuteur> payeurs = responsables.stream().filter(l -> Boolean.TRUE.equals(l.getResponsablePaiement())).toList();
        return (payeurs.isEmpty() ? responsables.stream().limit(1) : payeurs.stream()).map(EleveTuteur::getTuteur).toList();
    }

    /** Un SMS sans accent tient en un seul message (annexe B). */
    static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('’', '\'').replace("«", "\"").replace("»", "\"");
    }
}
