package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

/** Compte connecté et trace des actions de l'espace université. */
@Component
@RequiredArgsConstructor
class ContexteUniversite {

    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;
    private final EntityManager entityManager;
    private final DroitsCompte droitsCompte;
    private final PerimetreCompte perimetreCompte;

    Utilisateur utilisateur() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        // Un écran le demande jusqu'à dix-sept fois : la suite passe par l'identifiant, déjà en mémoire dans la transaction.
        String cle = ContexteUniversite.class.getName() + "/" + authentication.getName();
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete != null && requete.getAttribute(cle, RequestAttributes.SCOPE_REQUEST) instanceof UUID id) {
            return utilisateurRepository.findById(id).orElse(null);
        }
        Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
        if (requete != null && utilisateur != null) {
            requete.setAttribute(cle, utilisateur.getId(), RequestAttributes.SCOPE_REQUEST);
        }
        return utilisateur;
    }

    String nomComplet(UUID utilisateurId) {
        return utilisateurId == null ? null : utilisateurRepository.findById(utilisateurId)
                .map(u -> u.getPrenom() + " " + u.getNom()).orElse(null);
    }

    UUID utilisateurId() {
        Utilisateur utilisateur = utilisateur();
        return utilisateur == null ? null : utilisateur.getId();
    }

    /** Réserve une opération à la direction quand le droit dépend des données, et pas seulement de l'adresse appelée. */
    void exigerDirection(String operation) {
        Utilisateur utilisateur = utilisateur();
        if (utilisateur == null || utilisateur.getRole() != Role.ADMINISTRATEUR) {
            throw new RegleGestionException(operation + " est réservé à la direction.");
        }
    }

    boolean peut(Droit droit) {
        return droitsCompte.possede(utilisateur(), droit);
    }

    /** Ce que le compte connecté voit : à appliquer à toute liste qui mêle plusieurs formations. */
    Perimetre perimetre() {
        return perimetreCompte.courant();
    }

    /** À appeler après avoir cherché un étudiant par son matricule : les identifiants, eux, sont contrôlés avant. */
    void exigerVisible(Eleve eleve) {
        if (perimetre().parEtudiant(List.of(eleve), Eleve::getId).isEmpty()) {
            throw new RegleGestionException("L'étudiant " + eleve.getMatricule() + " n'est pas dans votre périmètre : voyez avec la direction.");
        }
    }

    /** Comme exigerDirection, sauf si la direction a donné ce droit. */
    void exiger(Droit droit, String operation) {
        if (!peut(droit)) {
            throw new RegleGestionException(operation + " est réservé à la direction.");
        }
    }

    /**
     * Numéro suivant « préfixe-année-00001 » de l'établissement. Le verrou dure jusqu'à la fin de la
     * transaction : deux agents n'obtiennent jamais le même numéro.
     */
    String numeroSuivant(String prefixe, BiFunction<UUID, String, Optional<String>> dernier) {
        UUID etablissementId = TenantContext.get();
        String debut = prefixe + "-" + Year.now().getValue() + "-";
        verrouiller(prefixe);
        int suivant = dernier.apply(etablissementId, debut)
                .map(n -> Integer.parseInt(n.substring(debut.length())) + 1).orElse(1);
        return debut + String.format("%05d", suivant);
    }

    /** Une opération à la fois dans l'établissement, jusqu'à la fin de la transaction. */
    void verrouiller(String operation) {
        entityManager.createNativeQuery("SELECT CAST(pg_advisory_xact_lock(hashtext(:cle)) AS text)")
                .setParameter("cle", TenantContext.get() + operation).getSingleResult();
    }

    void tracer(String action, String entite, UUID id, String avant, String apres) {
        journalAuditService.tracer(utilisateur(), action, entite, id, avant, apres);
    }
}
