package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record MatiereNiveauDto(
        UUID id,
        @NotNull UUID matiereId,
        @NotNull UUID niveauId,
        @NotNull @Positive BigDecimal coefficient,
        @NotNull @Positive BigDecimal volumeHoraireHebdo,
        UUID filiereId
) {}
