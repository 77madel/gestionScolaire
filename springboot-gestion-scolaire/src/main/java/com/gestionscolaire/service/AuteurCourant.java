package com.gestionscolaire.service;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Compte connecté, et trace de ce qu'il fait. */
@Component
@RequiredArgsConstructor
public class AuteurCourant {

    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    /** Null pour une tâche automatique ou une page publique. */
    public Utilisateur utilisateur() {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        return connecte == null ? null : utilisateurRepository.findByLogin(connecte.getName()).orElse(null);
    }

    public UUID id() {
        Utilisateur utilisateur = utilisateur();
        return utilisateur == null ? null : utilisateur.getId();
    }

    public void tracer(String action, String entite, UUID id, String avant, String apres) {
        journalAuditService.tracer(utilisateur(), action, entite, id, avant, apres);
    }
}
