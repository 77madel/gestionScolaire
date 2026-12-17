package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record MembreEquipeVitrineDto(
        UUID id,
        @NotBlank String nom,
        @NotBlank String fonction,
        String photo,
        @NotNull Integer ordre
) {}
