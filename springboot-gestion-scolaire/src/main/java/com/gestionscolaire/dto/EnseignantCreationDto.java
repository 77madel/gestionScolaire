package com.gestionscolaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Crée la fiche enseignant et son compte de connexion (rôle ENSEIGNANT) en une seule opération
 * atomique - sans quoi les deux restent indépendants et rien ne les relie jamais (cf. Enseignant.
 * utilisateur, jamais renseigné par aucun autre flux applicatif).
 */
public record EnseignantCreationDto(
        @Valid @NotNull EnseignantDto enseignant,
        @NotBlank String login,
        @NotBlank
        @Pattern(
                regexp = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$",
                message = "Le mot de passe doit contenir au moins 8 caractères, une majuscule, un chiffre et un caractère spécial."
        )
        String motDePasse
) {}
