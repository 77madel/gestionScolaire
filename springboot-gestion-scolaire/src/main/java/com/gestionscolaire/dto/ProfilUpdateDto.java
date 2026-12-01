package com.gestionscolaire.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Mise à jour du profil par l'utilisateur lui-même : volontairement limité à nom/prénom/
 * email/téléphone - ni le rôle, ni le login, ni le statut actif ne sont modifiables ici
 * (cf. UtilisateurController, réservé à l'administrateur).
 */
public record ProfilUpdateDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @Email String email,
        String telephone
) {}
