package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record ClasseDto(
        UUID id,
        @NotNull UUID niveauId,
        @NotNull UUID anneeScolaireId,
        @NotBlank String nom,
        @NotNull @Positive Integer effectifMax,
        UUID professeurPrincipalId,
        UUID filiereId
) {}
