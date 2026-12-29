package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.CanalFamille;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Un responsable vu depuis l'un de ses enfants : id est celui du lien, personneId celui du parent. */
public record TuteurDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotBlank @Size(max = 100) String nom,
        @NotBlank @Size(max = 100) String prenom,
        @NotBlank @Size(max = 50) String lienParente,
        @NotBlank @Size(max = 20) String telephone,
        @Email @Size(max = 150) String email,
        @Size(max = 255) String adresse,
        Boolean tuteurPrincipal,
        /** Informations de l'élève rattaché, pour l'affichage dans la liste globale des tuteurs. */
        String eleveNomComplet,
        String eleveMatricule,
        /** Non nul si un compte de connexion (rôle PARENT) a été créé pour ce tuteur - jamais fourni par le client. */
        UUID utilisateurId,
        /** À la création : un parent déjà connu de l'école, choisi dans la recherche. */
        UUID personneId,
        @Size(max = 20) String numeroWhatsapp,
        CanalFamille canalPrefere,
        @Size(max = 30) String langue,
        Boolean recoitBulletin,
        Boolean recoitAlertes,
        Boolean responsablePaiement,
        /** Ses autres enfants dans l'école. */
        List<String> autresEnfants
) {}
