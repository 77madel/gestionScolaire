package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * DTO dédié à la création d'un compte : reçoit le mot de passe en clair
 * (transmis une seule fois, sur canal HTTPS en production) pour qu'il soit
 * haché côté serveur avant stockage. Jamais retourné dans une réponse.
 */
public record UtilisateurCreateDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String motDePasse,
        @Email String email,
        String telephone,
        @NotNull Role role
) {}
