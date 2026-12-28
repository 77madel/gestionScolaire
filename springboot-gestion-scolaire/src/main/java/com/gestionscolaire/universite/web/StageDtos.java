package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.FonctionJury;
import com.gestionscolaire.universite.model.GenreMemoire;
import com.gestionscolaire.universite.model.PartieConvention;
import com.gestionscolaire.universite.model.StatutMemoire;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Stages, mémoires et soutenances. */
public final class StageDtos {

    private StageDtos() {
    }

    /** mots : ceux que le texte de la convention peut contenir ; ignorés à l'enregistrement. */
    public record ReglageStageDto(@NotNull @Min(1) @Max(100) Integer plafond, @NotNull @Min(30) @Max(100) Integer ressemblance, boolean avisExige,
                                  boolean creditsExiges, @NotNull @Min(0) @Max(60) Integer creditsManquants, boolean fraisExiges,
                                  @NotNull @Min(1) @Max(7) Integer juryMinimum, @NotBlank @Size(max = 6000) String convention, List<String> mots) {
    }

    // --- Stages ---

    public record EntrepriseDto(UUID id, String nom, String secteur, String adresse, String representant, String telephone, String email, boolean archivee, int stages) {
    }

    public record EntrepriseSaisieDto(@NotBlank @Size(max = 150) String nom, @Size(max = 100) String secteur, @NotBlank @Size(max = 255) String adresse,
                                      @NotBlank @Size(max = 150) String representant, @Size(max = 30) String telephone, @Email @Size(max = 150) String email) {
    }

    public record StageDto(UUID id, String numero, String matricule, String etudiant, String formation, UUID entrepriseId, String entreprise, UUID encadreurId, String encadreur,
                           String sujet, LocalDate debut, LocalDate fin, String maitre, String maitreTelephone, LocalDate signeEtudiant, LocalDate signeEntreprise,
                           LocalDate signeUniversite, boolean signee, String nomFichier, LocalDateTime annuleLe, String motifAnnulation) {
    }

    /** encadres : étudiants déjà confiés à cet enseignant dans l'année. */
    public record EncadreurDto(UUID id, String nom, long encadres) {
    }

    public record StagesDto(List<StageDto> stages, List<EntrepriseDto> entreprises, List<EncadreurDto> encadreurs) {
    }

    public record StageSaisieDto(@NotNull UUID anneeId, @NotBlank @Size(max = 30) String matricule, @NotNull UUID entrepriseId, UUID encadreurId,
                                 @NotBlank @Size(max = 300) String sujet, @NotNull LocalDate debut, @NotNull LocalDate fin, @NotBlank @Size(max = 150) String maitre,
                                 @Size(max = 30) String maitreTelephone) {
    }

    /** date absente : la signature est retirée. */
    public record SignatureDto(@NotNull PartieConvention partie, LocalDate date) {
    }

    public record MotifDto(@NotBlank @Size(max = 500) String motif) {
    }

    // --- Mémoires ---

    public record AvisMemoireDto(boolean favorable, String commentaire, int version, LocalDateTime le) {
    }

    public record MembreDto(FonctionJury fonction, UUID enseignantId, String nom) {
    }

    public record SoutenanceDto(UUID salleId, String salle, LocalDateTime debut, LocalDateTime fin, List<MembreDto> jury, BigDecimal note, String mention, String observations,
                                String numero, LocalDateTime noteLe) {
    }

    public record MemoireDto(UUID id, String matricule, String etudiant, UUID anneeId, String annee, String formation, GenreMemoire genre, String theme, String resume,
                             UUID directeurSouhaiteId, String directeurSouhaite, StatutMemoire statut, LocalDateTime proposeLe, String decisionMotif, UUID ecId, String ec,
                             UUID directeurId, String directeur, AvisMemoireDto avis, LocalDateTime autoriseLe, String derogation, SoutenanceDto soutenance,
                             Diffusion diffusion, LocalDateTime accordLe, LocalDateTime transmisLe) {
    }

    /** Thème déjà enregistré qui ressemble à celui-ci ; etudiant reste vide pour un autre étudiant. */
    public record ThemeProcheDto(String theme, String annee, String etudiant, int ressemblance) {
    }

    public record RendezVousDto(UUID id, LocalDate jour, String compteRendu, LocalDate prochain, String par) {
    }

    public record VersionDto(UUID id, int numero, String nomFichier, String commentaire, LocalDateTime deposeeLe, boolean finale) {
    }

    /** Condition de la soutenance (EF-STG-06). */
    public record ConditionDto(String libelle, boolean remplie, String detail) {
    }

    /** Ce que la personne connectée peut faire sur ce mémoire à cette étape. */
    public record DroitsMemoireDto(boolean decider, boolean encadrer, boolean autoriser, boolean deroger, boolean planifier, boolean noter, boolean transmettre) {
    }

    public record MemoireDetailDto(MemoireDto memoire, List<ThemeProcheDto> proches, List<RendezVousDto> rendezVous, List<VersionDto> versions, List<ConditionDto> conditions,
                                   DroitsMemoireDto droits) {
    }

    public record CoursMemoireDto(UUID id, String intitule, boolean propose) {
    }

    public record SalleSoutenanceDto(UUID id, String nom) {
    }

    /** Listes pour valider un thème et planifier une soutenance. */
    public record ChoixMemoireDto(List<CoursMemoireDto> cours, List<EncadreurDto> encadreurs, int plafond, List<SalleSoutenanceDto> salles, int juryMinimum) {
    }

    /** confirme : le thème est accepté malgré un thème proche. */
    public record DecisionThemeDto(boolean accepte, @Size(max = 500) String motif, UUID ecId, UUID directeurId, boolean confirme) {
    }

    public record RendezVousSaisieDto(@NotNull LocalDate jour, @NotBlank @Size(max = 2000) String compteRendu, LocalDate prochain) {
    }

    public record AvisMemoireSaisieDto(@NotNull Boolean favorable, @Size(max = 1000) String commentaire) {
    }

    /** derogation : motif de la direction quand une condition n'est pas remplie. */
    public record AutorisationDto(@Size(max = 500) String derogation) {
    }

    /** enseignantId, ou le nom d'une personne extérieure. */
    public record MembreSaisieDto(@NotNull FonctionJury fonction, UUID enseignantId, @Size(max = 150) String nom) {
    }

    public record SoutenanceSaisieDto(@NotNull UUID salleId, @NotNull LocalDate jour, @NotNull LocalTime debut, @NotNull LocalTime fin,
                                      @NotEmpty @Size(max = 10) List<@Valid @NotNull MembreSaisieDto> jury) {
    }

    public record NoteSoutenanceDto(@NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal note, @Size(max = 2000) String observations) {
    }

    // --- Étudiant ---

    public record ThemeSaisieDto(@NotNull GenreMemoire genre, @NotBlank @Size(max = 300) String theme, @NotBlank @Size(max = 3000) String resume, UUID directeurSouhaiteId) {
    }

    public record AccordDto(@NotNull Diffusion diffusion) {
    }

    /** peutProposer : une inscription de l'année ouverte attend un thème, nouveau ou à corriger. */
    public record MonMemoireDto(boolean peutProposer, MemoireDetailDto dossier, List<StageDto> stages, List<EncadreurDto> encadreurs) {
    }
}
