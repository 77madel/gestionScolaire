package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record EleveDto(
        UUID id,
        String matricule,
        @NotBlank @Size(max = 100) String nom,
        @NotBlank @Size(max = 100) String prenom,
        @NotNull @Past LocalDate dateNaissance,
        @Size(max = 100) String lieuNaissance,
        @NotNull Sexe sexe,
        String photo,
        @Size(max = 255) String adresse,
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
        @jakarta.validation.constraints.Email String email,
        @Size(max = 30) String matriculeOfficiel,
        @Size(max = 20) String nina,
        /** « Né vers » : seule l'année compte. */
        Boolean naissanceApproximative,
        @Size(max = 60) String nationalite,
        @Size(max = 200) String nomPere,
        @Size(max = 200) String nomMere,
        @Size(max = 100) String commune,
        Boolean accordDonnees,
        Boolean accordPhoto,
        LocalDate accordDate,
        @Size(max = 200) String accordPar
) {

    /** Ce qu'il faut pour reconnaître l'élève, sans rien de sa famille. */
    public EleveDto identite() {
        return new EleveDto(id, matricule, nom, prenom, null, null, sexe, photo, null, statutScolarite, statutDossier, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null);
    }
}
