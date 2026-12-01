package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record NoteDto(
        UUID id,
        @NotNull UUID evaluationId,
        @NotNull UUID eleveId,
        @NotNull BigDecimal valeur,
        UUID saisiParId,
        LocalDateTime dateSaisie
) {}
