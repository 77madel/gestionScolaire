package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.PorteeAnnonce;

import java.time.LocalDateTime;
import java.util.UUID;

/** Historique d'une diffusion d'annonce (qui, quand, à quelle cible, combien de destinataires) - cf. COM-02. */
public record AnnonceDto(
        UUID id,
        UUID expediteurId,
        String expediteurNomComplet,
        PorteeAnnonce portee,
        UUID classeId,
        UUID niveauId,
        String message,
        LocalDateTime dateEnvoi,
        int nombreDestinataires
) {}
