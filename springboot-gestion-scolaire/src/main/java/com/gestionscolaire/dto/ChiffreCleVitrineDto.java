package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ChiffreCleVitrineDto(
        UUID id,
        @NotBlank String libelle,
        @NotNull Integer valeur,
        String suffixe,
        String icone,
        @NotNull Integer ordre
) {}
