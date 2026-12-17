package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AtoutVitrineDto(
        UUID id,
        @NotBlank String titre,
        String description,
        @NotNull Integer ordre
) {}
