package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

import java.time.LocalDate;
import java.util.UUID;

public record EleveDto(
        UUID id,
        String matricule,
        @NotBlank String nom,
        @NotBlank String prenom,
        @NotNull @Past LocalDate dateNaissance,
        String lieuNaissance,
        @NotNull Sexe sexe,
        String photo,
        String adresse,
        StatutScolarite statutScolarite,
        StatutDossier statutDossier,
        LocalDate dateInscriptionInitiale,
        UUID utilisateurId,
        Integer nombreRedoublements,
        /**
         * E-mail de l'élève (facultatif). Si renseigné, un compte de connexion (rôle ELEVE) est créé
         * et ses identifiants lui sont envoyés à cette adresse, comme pour un enseignant ou un tuteur.
         * En lecture : l'e-mail du compte de l'élève.
         */
        @jakarta.validation.constraints.Email String email
) {}
