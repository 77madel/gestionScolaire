package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record MatiereNiveauDto(
        UUID id,
        @NotNull UUID matiereId,
        @NotNull UUID niveauId,
        @NotNull BigDecimal coefficient,
        @NotNull BigDecimal volumeHoraireHebdo,
        UUID filiereId
) {}
