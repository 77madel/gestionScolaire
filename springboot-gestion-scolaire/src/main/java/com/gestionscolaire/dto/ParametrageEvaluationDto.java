package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record ParametrageEvaluationDto(
        UUID id,
        @NotNull UUID niveauId,
        @NotNull UUID matiereId,
        @NotNull TypeEvaluation typeEvaluation,
        @Positive BigDecimal bareme,
        @Positive BigDecimal coefficient
) {}
