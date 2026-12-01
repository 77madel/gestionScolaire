package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Lecture seule : le journal d'audit est alimenté par le système, pas par l'API. */
public record JournalAuditDto(
        UUID id,
        UUID utilisateurId,
        String action,
        String entiteConcernee,
        UUID idEntite,
        String ancienneValeur,
        String nouvelleValeur,
        LocalDateTime dateAction
) {}
