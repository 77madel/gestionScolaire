package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record PartenaireVitrineDto(
        UUID id,
        @NotBlank String nom,
        String logo,
        String lienSiteWeb,
        @NotNull Integer ordre
) {}
