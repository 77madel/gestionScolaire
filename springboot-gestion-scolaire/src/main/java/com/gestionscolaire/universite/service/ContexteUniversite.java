package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Compte connecté et trace des actions de l'espace université. */
@Component
@RequiredArgsConstructor
class ContexteUniversite {

    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    Utilisateur utilisateur() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? null
                : utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    String nomComplet(UUID utilisateurId) {
        return utilisateurId == null ? null : utilisateurRepository.findById(utilisateurId)
                .map(u -> u.getPrenom() + " " + u.getNom()).orElse(null);
    }

    void tracer(String action, String entite, UUID id, String avant, String apres) {
        journalAuditService.tracer(utilisateur(), action, entite, id, avant, apres);
    }
}
