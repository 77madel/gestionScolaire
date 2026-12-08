package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.model.Utilisateur;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JournalAuditService {

    /** Enregistre une action sensible dans le journal d'audit. */
    JournalAudit tracer(Utilisateur auteur, String action, String entiteConcernee, UUID idEntite,
                         String ancienneValeur, String nouvelleValeur);

    List<JournalAudit> findByUtilisateur(UUID utilisateurId);

    List<JournalAudit> findByEntite(String entiteConcernee, UUID idEntite);
    Page<JournalAudit> findByUtilisateur(UUID utilisateurId, Pageable pageable);
    Page<JournalAudit> findByEntite(String entiteConcernee, UUID idEntite, Pageable pageable);

    /** Vue transversale tous établissements réservée au SUPER_ADMIN - cf. plan "Audit plateforme". */
    Page<JournalAudit> findPourPlateforme(UUID etablissementId, UUID utilisateurId, String action,
            String entiteConcernee, LocalDateTime depuis, LocalDateTime jusqua, Pageable pageable);
}
