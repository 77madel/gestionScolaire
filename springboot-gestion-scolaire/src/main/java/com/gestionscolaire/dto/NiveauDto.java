package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Cycle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record NiveauDto(
        UUID id,
        @NotBlank String libelle,
        @NotNull @Positive Integer ordre,
        @NotNull Cycle cycle,
        Integer bareme
) {}
