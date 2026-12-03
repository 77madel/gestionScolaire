package com.gestionscolaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Crée la fiche enseignant et son compte de connexion (rôle ENSEIGNANT) en une seule opération
 * atomique - sans quoi les deux restent indépendants et rien ne les relie jamais (cf. Enseignant.
 * utilisateur, jamais renseigné par aucun autre flux applicatif). Ne reçoit jamais de mot de
 * passe : il est généré par le serveur et envoyé par e-mail (cf. EnseignantServiceImpl.creerAvecCompte).
 */
public record EnseignantCreationDto(
        @Valid @NotNull EnseignantDto enseignant,
        @NotBlank String login
) {}
