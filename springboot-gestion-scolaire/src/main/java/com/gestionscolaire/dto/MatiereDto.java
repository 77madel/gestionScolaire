package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record MatiereDto(
        UUID id,
        @NotBlank String libelle,
        String code
) {}
