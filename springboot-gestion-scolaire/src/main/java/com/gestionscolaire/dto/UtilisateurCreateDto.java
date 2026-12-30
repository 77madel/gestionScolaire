package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * DTO dédié à la création d'un compte : ne reçoit jamais de mot de passe - il est généré par le
 * serveur et envoyé au titulaire, par e-mail ou à défaut par SMS dans une école ; il en choisit un nouveau dès sa première
 * connexion (cf. UtilisateurServiceImpl.creerAvecMotDePasseGenere).
 */
public record UtilisateurCreateDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @Email String email,
        String telephone,
        @NotNull Role role,
        LocalDate finAcces,
        /** Rôle créé par la direction, à la place des droits du rôle ; null sinon. */
        UUID roleCreeId
) {}
