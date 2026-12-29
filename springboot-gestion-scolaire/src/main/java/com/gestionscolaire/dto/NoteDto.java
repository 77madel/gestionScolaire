package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record NoteDto(
        UUID id,
        @NotNull UUID evaluationId,
        @NotNull UUID eleveId,
        // La borne supérieure dépend du barème de l'évaluation (dynamique) - vérifiée dans NoteServiceImpl.
        @NotNull @PositiveOrZero BigDecimal valeur,
        UUID saisiParId,
        LocalDateTime dateSaisie,
        com.gestionscolaire.model.enums.StatutNote statut
) {}
