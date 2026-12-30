package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record ClasseDto(
        UUID id,
        @NotNull UUID niveauId,
        @NotNull(message = "aucune année scolaire active : activez une année scolaire avant de créer une classe") UUID anneeScolaireId,
        @NotBlank String nom,
        @NotNull @Positive Integer effectifMax,
        UUID professeurPrincipalId,
        UUID filiereId,
        com.gestionscolaire.model.enums.Vacation vacation,
        UUID salleId
) {}
