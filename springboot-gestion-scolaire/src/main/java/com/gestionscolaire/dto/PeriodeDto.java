package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record PeriodeDto(
        UUID id,
        @NotBlank String libelle,
        @NotNull UUID anneeScolaireId,
        @NotNull LocalDate dateDebut,
        @NotNull LocalDate dateFin,
        @NotNull LocalDate dateLimiteSaisieNotes,
        boolean periodeFinale
) {}
