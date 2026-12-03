package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * DTO dédié à la création d'un compte : ne reçoit jamais de mot de passe - il est généré par le
 * serveur et envoyé par e-mail au titulaire, qui doit en choisir un nouveau dès sa première
 * connexion (cf. UtilisateurServiceImpl.creerAvecMotDePasseGenere).
 */
public record UtilisateurCreateDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @NotBlank @Email String email,
        String telephone,
        @NotNull Role role
) {}
