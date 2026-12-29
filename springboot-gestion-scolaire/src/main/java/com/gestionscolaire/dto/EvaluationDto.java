package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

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
        @Positive BigDecimal bareme,
        @Positive BigDecimal coefficient,
        LocalDate dateLimiteDerogation,
        @jakarta.validation.constraints.Size(max = 100) String libelle
) {}
