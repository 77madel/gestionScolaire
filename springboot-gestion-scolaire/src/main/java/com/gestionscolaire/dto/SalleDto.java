package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record SalleDto(
        UUID id,
        @NotBlank String nom,
        @NotNull @Positive Integer capacite,
        String typeEquipement
) {}
