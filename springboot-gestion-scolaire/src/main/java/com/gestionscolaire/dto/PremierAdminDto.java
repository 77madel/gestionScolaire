package com.gestionscolaire.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Premier compte administrateur créé en même temps qu'un nouvel établissement
 * - cf. EtablissementService.creerAvecPremierAdmin / V32__multi_etablissement.sql.
 * Le rôle est toujours ADMINISTRATEUR (jamais transmis par le client).
 */
public record PremierAdminDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @NotBlank
        @Pattern(
                regexp = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$",
                message = "Le mot de passe doit contenir au moins 8 caractères, une majuscule, un chiffre et un caractère spécial."
        )
        String motDePasse,
        @Email String email,
        String telephone
) {}
