package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutSoumission;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Vue enseignant d'une soumission (avec l'identité de l'élève) - /api/devoir-soumissions. */
public record DevoirSoumissionDto(
        UUID id,
        UUID devoirId,
        UUID eleveId,
        String eleveNomComplet,
        String eleveMatricule,
        LocalDateTime dateSoumission,
        String nomFichierReponse,
        StatutSoumission statut,
        BigDecimal note,
        String appreciation,
        String nomFichierCorrige,
        boolean aFichierCorrige,
        LocalDateTime dateCorrection
) {}
