package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record ParametrageEvaluationDto(
        UUID id,
        @NotNull UUID niveauId,
        @NotNull UUID matiereId,
        @NotNull TypeEvaluation typeEvaluation,
        BigDecimal bareme,
        BigDecimal coefficient
) {}
