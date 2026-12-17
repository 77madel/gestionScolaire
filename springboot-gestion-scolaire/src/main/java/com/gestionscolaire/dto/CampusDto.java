package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CampusDto(
        UUID id,
        @NotBlank String nom,
        String adresse,
        String telephone,
        String lienGoogleMaps,
        @NotNull Integer ordre
) {}
