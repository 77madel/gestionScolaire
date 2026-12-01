package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutCompte;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record EnseignantDto(
        UUID id,
        UUID utilisateurId,
        @NotBlank String matriculeEnseignant,
        @NotBlank String nom,
        @NotBlank String prenom,
        String specialite,
        String telephone,
        String email,
        LocalDate dateEmbauche,
        StatutCompte statut,
        BigDecimal volumeHoraireMax
) {}
