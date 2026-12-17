package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TuteurDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String lienParente,
        @NotBlank String telephone,
        String email,
        String adresse,
        Boolean tuteurPrincipal,
        /** Informations de l'élève rattaché, pour l'affichage dans la liste globale des tuteurs. */
        String eleveNomComplet,
        String eleveMatricule,
        /** Non nul si un compte de connexion (rôle PARENT) a été créé pour ce tuteur - jamais fourni par le client. */
        UUID utilisateurId
) {}
