package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SalleDto(
        UUID id,
        @NotBlank String nom,
        @NotNull Integer capacite,
        String typeEquipement
) {}
