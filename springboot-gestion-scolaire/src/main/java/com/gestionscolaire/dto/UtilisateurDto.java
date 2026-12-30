package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO de lecture/mise à jour du profil - ne contient jamais le mot de passe
 * (ni en clair, ni haché). La création passe par UtilisateurCreateDto et le
 * changement de mot de passe par ChangePasswordDto.
 */
public record UtilisateurDto(
        UUID id,
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @Email String email,
        String telephone,
        /** Chemin relatif de la photo de profil (cf. StorageService) - null si aucune n'a été envoyée. */
        String photo,
        @NotNull Role role,
        Boolean statutActif,
        LocalDateTime dateCreation,
        LocalDateTime derniereConnexion,
        boolean motDePasseAChanger,
        /** Dernier jour d'accès ; null : pas de fin. */
        LocalDate finAcces,
        /** Fin de validité du code provisoire envoyé par SMS ; null s'il n'y en a pas. */
        LocalDateTime codeProvisoireExpireLe,
        /** Rôle créé par la direction, à la place des droits du rôle ; null sinon. */
        UUID roleCreeId,
        /** Nom de ce rôle, en lecture seulement. */
        String nomRole
) {}
