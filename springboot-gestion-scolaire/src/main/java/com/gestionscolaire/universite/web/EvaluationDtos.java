package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.AbsenceJustifiee;
import com.gestionscolaire.universite.model.Arrondi;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.NoteRetenue;
import com.gestionscolaire.universite.model.RattrapageRemplace;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.StatutCorrection;
import com.gestionscolaire.universite.model.TypeEvaluation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Règles d'évaluation, épreuves et notes échangées avec l'application. */
public final class EvaluationDtos {

    private EvaluationDtos() {
    }

    // --- Règles ---

    /** Règles bornées (PR-13) ; ce qui relie deux valeurs est vérifié par le service. */
    public record ReglesEvaluationDto(
            @NotNull @Min(1) @Max(60) Integer creditsParSemestre,
            @NotNull @Min(0) @Max(100) Integer poidsControleContinu,
            @NotNull @Min(0) @Max(100) Integer poidsExamen,
            @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal seuilValidation,
            @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal noteEliminatoire,
            @NotNull Boolean compensationDansUe,
            @NotNull Boolean compensationEntreUe,
            @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal moyenneUeMinimum,
            @NotNull AbsenceJustifiee absenceJustifiee,
            @NotNull Boolean ecConserves,
            @NotNull RattrapageRemplace rattrapageRemplace,
            @NotNull NoteRetenue noteRetenue,
            @NotNull Arrondi arrondi,
            /** Absent : 0, aucun passage avec dette. */
            @Min(0) @Max(120) int creditsDetteMax,
            /** Absent : un prérequis manquant est seulement signalé. */
            boolean prerequisBloquants) {
    }

    /** ecartCorrecteurs : points sur 20 ; absent, il ne change pas. */
    public record ReglageEvaluationDto(@NotNull @Valid ReglesEvaluationDto regles,
                                       @NotNull @Min(1) @Max(120) Integer delaiSaisieJours,
                                       @NotNull Boolean saisieParPersonnel,
                                       @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal ecartCorrecteurs) {
    }

    /** Changement des règles d'une maquette déjà validée (RG-EVA-12). */
    public record DecisionReglesDto(@NotBlank @Size(max = 500) String motif, @NotNull @Valid ReglesEvaluationDto regles) {
    }

    // --- Cours et épreuves ---

    /**
     * Un EC pour une année. remplies et attendues : cases de la session 1 dont l'épreuve est passée.
     * limite : dernier jour pour saisir, une fois une épreuve passée. manques : ce qui empêche de transmettre.
     */
    public record CoursNotesDto(UUID anneeId, String annee, UUID ecId, String code, String intitule, String ue, String formation, int semestre,
                                List<String> groupes, List<String> enseignants, int etudiants, int epreuves, int remplies, int attendues,
                                LocalDate limite, boolean enRetard, StatutControle session1, StatutControle session2, List<String> manques) {
    }

    /** passee : on peut saisir ses notes. etudiants : ceux qui la passent. */
    public record EpreuveDto(UUID id, TypeEvaluation type, String intitule, LocalDate date, Integer poids, BigDecimal bareme, UUID remplaceId,
                             boolean passee, int remplies, int etudiants, boolean doubleCorrection) {
    }

    /** poids : exigé, sauf pour un remplacement ou un rattrapage. */
    public record EpreuveSaisieDto(@NotNull TypeEvaluation type, @NotBlank @Size(max = 100) String intitule, @NotNull LocalDate date,
                                   @Min(1) @Max(100) Integer poids,
                                   @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal bareme,
                                   UUID remplaceId) {
    }

    /** Contrôle d'une session ; manques : ce qui empêche de transmettre ou de verrouiller. */
    public record SessionDto(StatutControle statut, List<String> manques, String transmisPar, LocalDateTime transmisLe,
                             String verrouillePar, LocalDateTime verrouilleLe, String motifRenvoi) {
    }

    /** Dates entre lesquelles placer une épreuve ; absentes si le calendrier ne les fixe pas. */
    public record DatesDto(LocalDate debut, LocalDate fin) {
    }

    /** aRattraper absent : la session 1 n'est pas encore verrouillée pour toute l'UE. modifiable : pour la personne connectée. */
    public record CoursDetailDto(CoursNotesDto cours, int poidsControleContinu, List<EpreuveDto> epreuves, SessionDto session1, SessionDto session2,
                                 DatesDto cours1, DatesDto examens, DatesDto rattrapages, Integer aRattraper, boolean modifiable,
                                 boolean peutSaisir, boolean peutVerrouiller) {
    }

    public record SessionSaisieDto(@NotNull @Min(1) @Max(2) Integer session, @Size(max = 500) String motif) {
    }

    // --- Notes ---

    /** etat absent : case vide. justificatif : une absence ce jour-là est couverte par un justificatif accepté. correction : demande en attente. */
    public record LigneNoteDto(UUID inscriptionId, String matricule, String nom, String prenom, List<String> groupes, EtatNote etat, BigDecimal valeur,
                               int version, boolean justificatif, boolean correction) {
    }

    /** anonyme : les lignes portent un numéro de copie à la place du matricule, sans aucun nom. saisissable : la personne connectée peut encore écrire. raison : pourquoi non. */
    public record FeuilleNotesDto(CoursNotesDto cours, EpreuveDto epreuve, StatutControle statut, boolean saisissable, String raison, boolean anonyme,
                                  List<LigneNoteDto> lignes, List<CorrectionDto> corrections) {
    }

    /** etat absent : vide la case. version : celle que la personne avait sous les yeux. */
    public record NoteSaisieDto(@NotNull UUID inscriptionId, EtatNote etat, BigDecimal valeur, int version) {
    }

    public record NotesSaisieDto(@NotEmpty @Size(max = 2000) List<@NotNull @Valid NoteSaisieDto> notes) {
    }

    public record RefusNoteDto(UUID inscriptionId, String message) {
    }

    /** lignes : celles envoyées, telles que le serveur les garde. refus : les autres notes sont enregistrées quand même. */
    public record NotesEnregistreesDto(List<LigneNoteDto> lignes, List<RefusNoteDto> refus) {
    }

    public record AnomalieImportDto(int ligne, String matricule, String message) {
    }

    /** Rien n'est enregistré tant qu'il reste une anomalie. */
    public record ImportNotesDto(int nouvelles, int modifiees, int identiques, int vides, boolean enregistre, List<AnomalieImportDto> anomalies) {
    }

    // --- Corrections après verrouillage ---

    public record DemandeCorrectionDto(@NotNull UUID inscriptionId, @NotNull EtatNote etat, BigDecimal valeur, @NotBlank @Size(max = 500) String motif) {
    }

    public record DecisionCorrectionDto(@NotNull Boolean acceptee, @Size(max = 500) String motif) {
    }

    /** decidable : par la personne connectée. */
    public record CorrectionDto(UUID id, UUID evaluationId, String epreuve, String cours, String matricule, String etudiant, BigDecimal bareme,
                                EtatNote ancienEtat, BigDecimal ancienneValeur, EtatNote nouvelEtat, BigDecimal nouvelleValeur, String motif,
                                StatutCorrection statut, String demandeePar, LocalDateTime demandeeLe, String decideePar, LocalDateTime decideeLe,
                                String decisionMotif, boolean decidable) {
    }

    // --- Résultats provisoires ---

    public record ResultatEcDto(UUID ecId, String code, String intitule, BigDecimal coefficient, BigDecimal moyenne, String etat, boolean aRepasser) {
    }

    public record ResultatUeDto(UUID ueId, String code, String intitule, int credits, BigDecimal moyenne, String etat, List<ResultatEcDto> ecs) {
    }

    /** complet : toutes les notes utiles sont connues. */
    public record ResultatDto(BigDecimal moyenne, int creditsAcquis, int credits, boolean complet, List<ResultatUeDto> ues) {
    }

    /** session2 absente : l'étudiant n'a pas de note de rattrapage. */
    public record ResultatEtudiantDto(UUID inscriptionId, String matricule, String nom, String prenom, ResultatDto session1, ResultatDto session2) {
    }

    /** ecsNonVerrouilles : leurs notes peuvent encore changer. */
    public record ResultatsSemestreDto(List<String> ecsNonVerrouilles, List<ResultatEtudiantDto> etudiants) {
    }

    // --- Étudiant : ses épreuves, sans aucune note avant la signature du PV (RG-EVA-11) ---

    /** debut, fin, salle et place : une fois la convocation envoyée. */
    public record MonEpreuveDto(String cours, String ue, int semestre, TypeEvaluation type, String intitule, LocalDate date, Integer part,
                                LocalDateTime debut, LocalDateTime fin, String salle, Integer place) {
    }
}
