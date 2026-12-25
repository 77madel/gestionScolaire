package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.Diplome;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.TypeUnite;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Objets échangés par l'API /api/universite. */
public final class UniversiteDto {

    private UniversiteDto() {
    }

    public record UniteDto(UUID id, UUID parentId, @NotNull TypeUnite type,
                           @NotBlank @Size(max = 20) String code,
                           @NotBlank @Size(max = 150) String intitule,
                           boolean archivee) {
    }

    public record FormationDto(UUID id, @NotNull UUID uniteId, String uniteIntitule,
                               @NotBlank @Size(max = 20) String code,
                               @NotBlank @Size(max = 150) String intitule,
                               @NotNull Diplome diplome,
                               @Size(max = 120) String domaine,
                               @Size(max = 120) String mention,
                               @Size(max = 120) String specialite,
                               @NotNull @Min(1) @Max(12) Integer nombreSemestres,
                               boolean archivee) {
    }

    /** Règles d'évaluation bornées (PR-13) ; la somme des poids est vérifiée par le service. */
    public record ReglesDto(@NotBlank @Size(max = 40) String promotion,
                            @NotNull @Min(1) @Max(60) Integer creditsParSemestre,
                            @NotNull @Min(0) @Max(100) Integer poidsControleContinu,
                            @NotNull @Min(0) @Max(100) Integer poidsExamen,
                            @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal seuilValidation,
                            @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal noteEliminatoire,
                            boolean compensationEntreUe) {
    }

    public record NouvelleMaquetteDto(@NotNull UUID formationId, @NotBlank @Size(max = 40) String promotion) {
    }

    public record DuplicationDto(@NotBlank @Size(max = 40) String promotion) {
    }

    public record RetourDto(@NotBlank @Size(max = 500) String motif) {
    }

    public record MaquetteResumeDto(UUID id, UUID formationId, String formationCode, String formationIntitule,
                                    int version, String promotion, StatutMaquette statut) {
    }

    public record UeDto(UUID id, @NotNull @Min(1) @Max(12) Integer semestre,
                        @NotBlank @Size(max = 20) String code,
                        @NotBlank @Size(max = 150) String intitule,
                        @NotNull NatureUe nature,
                        @NotNull @Min(1) @Max(60) Integer credits,
                        @Size(max = 40) String groupeOption) {
    }

    public record EcDto(UUID id, @NotBlank @Size(max = 20) String code,
                        @NotBlank @Size(max = 150) String intitule,
                        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 3, fraction = 2) BigDecimal coefficient,
                        @NotNull @Min(0) @Max(1000) Integer heuresCm,
                        @NotNull @Min(0) @Max(1000) Integer heuresTd,
                        @NotNull @Min(0) @Max(1000) Integer heuresTp,
                        @NotNull @Min(0) @Max(1000) Integer heuresTpe) {
    }

    public record UeDetailDto(UeDto ue, List<EcDto> ecs, int heuresTotal) {
    }

    /** Crédits et heures d'un étudiant dans le semestre : une seule UE compte par groupe d'options. */
    public record SemestreDto(int numero, int credits, int heuresTotal, List<UeDetailDto> ues) {
    }

    public record MaquetteDto(UUID id, FormationDto formation, int version, StatutMaquette statut, ReglesDto regles,
                              List<SemestreDto> semestres, int creditsTotal, int heuresTotal,
                              /* Ce qui empêche encore de publier la maquette ; vide si elle est conforme. */
                              List<String> anomalies,
                              String soumisePar, LocalDateTime soumiseLe,
                              String valideePar, LocalDateTime valideeLe, String motifRetour) {
    }

    public record TableauBordDto(String universite, String anneeAcademique, long etudiantsActifs, long enseignants,
                                 long facultes, long departements, long formations,
                                 long maquettesValidees, long maquettesBrouillon,
                                 List<FormationsParDiplomeDto> formationsParDiplome,
                                 List<MaquetteResumeDto> maquettesAValider,
                                 List<FormationDto> formationsSansMaquetteValidee,
                                 long candidaturesAExaminer, long inscriptionsEnAttente, long cartesAImprimer) {
    }

    public record FormationsParDiplomeDto(Diplome diplome, long nombre) {
    }
}
