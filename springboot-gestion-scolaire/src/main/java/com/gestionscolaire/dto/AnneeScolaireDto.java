package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record AnneeScolaireDto(
        UUID id,
        @NotBlank String libelle,
        @NotNull LocalDate dateDebut,
        @NotNull LocalDate dateFin,
        StatutAnneeScolaire statut
) {}
