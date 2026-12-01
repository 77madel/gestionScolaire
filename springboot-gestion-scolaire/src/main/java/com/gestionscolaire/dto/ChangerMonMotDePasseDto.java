package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Changement de mot de passe par l'utilisateur lui-même : contrairement à
 * UtilisateurController#changerMotDePasse (réservé à l'administrateur), on exige ici l'ancien
 * mot de passe pour confirmer que c'est bien le titulaire du compte qui agit. Le nouveau mot de
 * passe doit respecter la même règle de robustesse que celle affichée côté client (mon-compte.component) :
 * 8 caractères minimum, une majuscule, un chiffre, un caractère spécial.
 */
public record ChangerMonMotDePasseDto(
        @NotBlank String ancienMotDePasse,
        @NotBlank
        @Pattern(
                regexp = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$",
                message = "Le mot de passe doit contenir au moins 8 caractères, une majuscule, un chiffre et un caractère spécial."
        )
        String nouveauMotDePasse
) {}
