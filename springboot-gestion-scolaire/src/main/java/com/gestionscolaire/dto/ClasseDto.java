package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ClasseDto(
        UUID id,
        @NotNull UUID niveauId,
        @NotNull UUID anneeScolaireId,
        @NotBlank String nom,
        @NotNull Integer effectifMax,
        UUID professeurPrincipalId,
        UUID filiereId
) {}
