package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record NiveauDto(
        UUID id,
        @NotBlank String libelle,
        @NotNull Integer ordre,
        String cycle
) {}
