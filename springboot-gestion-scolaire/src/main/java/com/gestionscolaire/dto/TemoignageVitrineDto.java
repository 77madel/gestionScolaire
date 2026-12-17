package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TemoignageVitrineDto(
        UUID id,
        @NotBlank String nom,
        String promotion,
        @NotBlank String citation,
        String photo,
        @NotNull Integer ordre
) {}
