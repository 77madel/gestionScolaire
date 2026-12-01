package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeSupport;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * urlExterne n'est renseigné que pour un support de type LIEN (le frontend ouvre directement
 * cette URL) ; pour les autres types, le téléchargement passe par GET /api/supports/{id}/fichier.
 */
public record SupportDto(
        UUID id,
        String titre,
        TypeSupport type,
        String nomFichierOriginal,
        String urlExterne,
        Integer ordre,
        LocalDateTime dateAjout
) {}
