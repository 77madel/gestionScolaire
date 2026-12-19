package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.RegleRattrapage;
import com.gestionscolaire.universite.model.SessionExamen;
import com.gestionscolaire.universite.service.CalculLmd;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Échanges JSON du module LMD (/api/lmd). */
public final class LmdDto {

    private LmdDto() {
    }

    public record Parcours(UUID id, String domaine, String mention, String libelle, List<Groupe> groupes) {
    }

    public record Groupe(UUID id, String nom, UUID niveauId) {
    }

    public record SaisieParcours(@NotBlank @Size(max = 120) String domaine, @NotBlank @Size(max = 120) String mention,
                                 @NotBlank @Size(max = 120) String libelle, List<UUID> groupeIds) {
    }

    public record Semestre(UUID id, int numero, String code, UUID niveauId, String niveau, int creditsTotal, List<Ue> ues) {
    }

    public record Ue(UUID id, String code, String libelle, int credits, List<Ecue> ecues) {
    }

    public record Ecue(UUID id, String libelle, BigDecimal coefficient) {
    }

    public record SaisieSemestre(@NotNull UUID parcoursId, @NotNull UUID niveauId, @NotNull @Min(1) @Max(10) Integer numero) {
    }

    public record SaisieUe(@NotNull UUID semestreId, @NotBlank @Size(max = 20) String code,
                           @NotBlank @Size(max = 150) String libelle, @NotNull @Min(1) @Max(30) Integer credits) {
    }

    public record SaisieEcue(@NotNull UUID ueId, @NotBlank @Size(max = 150) String libelle,
                             @NotNull @DecimalMin("0.01") @DecimalMax("100") BigDecimal coefficient) {
    }

    public record SaisieNote(@NotNull UUID ecueId, @NotNull UUID eleveId, @NotNull UUID anneeScolaireId,
                             @NotNull SessionExamen session,
                             @NotNull @DecimalMin("0") @DecimalMax("20") BigDecimal valeur) {
    }

    /** Une ligne de la grille de saisie d'un ECUE. */
    public record LigneNote(UUID eleveId, String matricule, String nom, String prenom, String groupe, BigDecimal valeur,
                            boolean saisieAutorisee) {
    }

    public record ResultatEtudiant(UUID eleveId, String matricule, String nom, String prenom, String groupe,
                                   CalculLmd.ResultatSemestre resultat) {
    }

    public record Releve(String etablissement, String domaine, String mention, String parcours, String semestre,
                         String niveau, String anneeUniversitaire, String matricule, String nom, String prenom,
                         LocalDate dateNaissance, String lieuNaissance, CalculLmd.ResultatSemestre resultat) {
    }

    public record CreditsSemestre(String semestre, int creditsAcquis, int creditsTotal, boolean valide) {
    }

    public record Progression(UUID eleveId, String matricule, String nom, String prenom, String groupe, int creditsAcquis,
                              int creditsTotal, CalculLmd.DecisionLmd decision, List<CreditsSemestre> semestres) {
    }

    public record Parametres(@NotNull @DecimalMin("0") @DecimalMax("20") BigDecimal seuilValidation,
                             @NotNull Boolean compensation, @NotNull RegleRattrapage regleRattrapage,
                             @NotNull @Min(0) @Max(60) Integer detteCreditsMax) {
    }
}
