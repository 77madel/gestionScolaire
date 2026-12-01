package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record EvaluationDto(
        UUID id,
        @NotNull UUID matiereId,
        @NotNull UUID classeId,
        @NotNull UUID enseignantId,
        @NotNull UUID periodeId,
        @NotNull TypeEvaluation typeEvaluation,
        @NotNull LocalDate date,
        BigDecimal bareme,
        BigDecimal coefficient,
        LocalDate dateLimiteDerogation
) {}
