package com.gestionscolaire.frais;

import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.messages.MessagesFamilles.Message;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.event.*;

import java.util.*;

/** Écrit à qui paie pour l'élève, et à personne d'autre (règle 27). */
@Component
@RequiredArgsConstructor
class MessagesPaiement {

    private static final String LIEN = "/espace-eleve/frais";

    private final EleveTuteurRepository lienRepository;
    private final EleveRepository eleveRepository;
    private final MessagesFamilles messages;

    /** Le paiement est déjà enregistré : un message raté n'y change rien. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void confirmer(PaiementEnregistre p) {
        if (!p.aConfirmer()) {
            return;
        }
        TenantContext.set(p.etablissementId());
        envoyer(p.eleveId(), TypeMessageFamille.PAIEMENT, "Paiement reçu", Map.of("montant", p.montant(), "recu", p.recu()));
    }

    /** Vrai si au moins une personne peut le recevoir. */
    boolean envoyer(UUID eleveId, TypeMessageFamille type, String titre, Map<String, String> valeurs) {
        Eleve eleve = eleveRepository.findById(eleveId).orElseThrow();
        Map<String, String> completes = new HashMap<>(valeurs);
        completes.put("enfant", eleve.getPrenom() + " " + eleve.getNom().charAt(0) + ".");
        boolean prevenu = false;
        for (Tuteur t : payeurs(eleveId)) {
            prevenu |= messages.envoyer(new Message(t, eleve, type, titre, completes, LIEN, null));
        }
        return prevenu;
    }

    private List<Tuteur> payeurs(UUID eleveId) {
        List<EleveTuteur> responsables = lienRepository.findByEleveIdOrderByTuteurPrincipalDescId(eleveId);
        List<EleveTuteur> payeurs = responsables.stream().filter(l -> Boolean.TRUE.equals(l.getResponsablePaiement())).toList();
        return (payeurs.isEmpty() ? responsables.stream().limit(1) : payeurs.stream()).map(EleveTuteur::getTuteur).toList();
    }
}
