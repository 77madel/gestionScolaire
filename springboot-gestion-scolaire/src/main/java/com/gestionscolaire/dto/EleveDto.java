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
        Integer nombreRedoublements
) {}
