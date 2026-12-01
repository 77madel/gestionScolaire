package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record GenererLettreAvertissementDto(
        @NotNull UUID eleveId,
        @NotNull LocalDate debut,
        @NotNull LocalDate fin,
        @NotBlank String contenu,
        @NotNull UUID saisiParId
) {}
