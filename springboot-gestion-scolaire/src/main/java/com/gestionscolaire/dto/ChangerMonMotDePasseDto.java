package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Changement de mot de passe par l'utilisateur lui-même : contrairement à
 * UtilisateurController#changerMotDePasse (réservé à l'administrateur), on exige ici l'ancien
 * mot de passe pour confirmer que c'est bien le titulaire du compte qui agit.
 */
public record ChangerMonMotDePasseDto(
        @NotBlank String ancienMotDePasse,
        @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String nouveauMotDePasse
) {}
