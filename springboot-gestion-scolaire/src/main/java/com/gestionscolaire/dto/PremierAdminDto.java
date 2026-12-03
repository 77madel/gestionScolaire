package com.gestionscolaire.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Premier compte administrateur créé en même temps qu'un nouvel établissement
 * - cf. EtablissementService.creerAvecPremierAdmin / V32__multi_etablissement.sql.
 * Le rôle est toujours ADMINISTRATEUR (jamais transmis par le client). Ne reçoit jamais de mot
 * de passe : il est généré par le serveur et envoyé par e-mail (cf.
 * UtilisateurServiceImpl.creerAvecMotDePasseGenere) - l'adresse est donc obligatoire.
 */
public record PremierAdminDto(
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotBlank String login,
        @NotBlank @Email String email,
        String telephone
) {}
