package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutCompte;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record EnseignantDto(
        UUID id,
        UUID utilisateurId,
        String matriculeEnseignant,
        @NotBlank String nom,
        @NotBlank String prenom,
        String specialite,
        @Pattern(regexp = "^$|^\\+?[0-9 .-]{8,20}$", message = "Numéro de téléphone invalide.") String telephone,
        String email,
        @PastOrPresent(message = "La date d'embauche ne peut pas être dans le futur.") LocalDate dateEmbauche,
        StatutCompte statut,
        BigDecimal volumeHoraireMax
) {}
