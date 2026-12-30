package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record AffectationEnseignantDto(
        UUID id,
        @NotNull UUID enseignantId,
        @NotNull UUID classeId,
        @NotNull UUID matiereId,
        @NotNull UUID anneeScolaireId,
        @NotNull @Positive BigDecimal volumeHoraire,
        String codeRegroupement
) {}
