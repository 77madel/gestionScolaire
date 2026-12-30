package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Fin d'année des écoles : décisions du conseil, orientation, rentrée et anciens élèves. */
public final class PassageDtos {

    private PassageDtos() {
    }

    // --- Décisions ---

    /** moyennes : celle de chaque période, dans l'ordre. resultatExamen : au DEF, au BAC, au CAP ou au BT. */
    public record DecisionLigneDto(UUID id, UUID eleveId, String matricule, String eleve, UUID classeId, String classe, int bareme, BigDecimal moyenneAnnuelle, List<BigDecimal> moyennes, BigDecimal heuresAbsence, Integer retards,
                                   BigDecimal conduite, long incidents, int redoublements, boolean alerteRedoublements, String examen, ResultatExamen resultatExamen, PropositionFinAnnee proposition, TypeDecision type,
                                   MotifSortie motifSortie, UUID niveauId, String niveau, UUID filiereId, String filiere, String motif, LocalDate familleEntendueLe, StatutDecision statut, LocalDate valideeLe, String valideePar,
                                   List<String> voeux) {
    }

    /** sansProposition : élèves pour qui rien n'est encore proposé. */
    public record ClasseDecisionsDto(UUID classeId, String classe, int eleves, int enAttente, int validees, int sansProposition) {
    }

    /** Ce que le conseil décide. niveauId et filiereId vides : ceux de la proposition. */
    public record ChoixConseilDto(UUID niveauId, TypeDecision type, UUID filiereId, @Size(max = 255) String motif, @PastOrPresent LocalDate familleEntendueLe, boolean demandeFamille) {
    }

    /** type vide : la proposition de chacun. */
    public record LotDecisionsDto(@NotEmpty(message = "Choisissez au moins un élève.") List<@NotNull UUID> decisions, TypeDecision type, boolean demandeFamille) {
    }

    public record RefusDto(String eleve, String raison) {
    }

    public record BilanDto(int faits, List<RefusDto> refus) {
    }

    /** Seuils sur 20 ; divisés par deux où l'on note sur 10. */
    public record ReglagePassageDto(@NotNull @DecimalMin("0") @DecimalMax("20") BigDecimal seuilPassage, @NotNull @DecimalMin("0") @DecimalMax("20") BigDecimal seuilConseil, @Min(1) @Max(10) int redoublementsMax,
                                    @Min(1) @Max(6) int voeuxMax, LocalDate voeuxJusquAu) {
    }

    // --- Orientation ---

    public record VoeuDto(@NotNull UUID filiereId, String filiere, AvisOrientation avis) {
    }

    public record MatiereMoyenneDto(String matiere, BigDecimal moyenne) {
    }

    public record EleveOrientationDto(UUID inscriptionId, String matricule, String eleve, BigDecimal moyenneAnnuelle, List<MatiereMoyenneDto> matieres, List<VoeuDto> voeux, String decision, String serieValidee) {
    }

    /** places : dans les classes du niveau suivant. valides : élèves déjà orientés vers cette filière. premiersVoeux : ceux qui la demandent d'abord. */
    public record PlacesFiliereDto(UUID filiereId, String filiere, int places, int valides, int premiersVoeux) {
    }

    public record ClasseOrientationDto(UUID classeId, String classe, String niveauSuivant, int bareme, int voeuxMax, String anneeDesPlaces, List<PlacesFiliereDto> filieres, List<EleveOrientationDto> eleves) {
    }

    public record ClasseChoixDto(UUID id, String nom) {
    }

    public record VoeuxSaisieDto(@NotNull @Size(max = 6) List<@NotNull @Valid VoeuDto> voeux) {
    }

    /** ouvert : la famille peut encore changer ses vœux. */
    public record VoeuxFamilleDto(boolean ouvert, LocalDate jusquAu, int voeuxMax, String niveauSuivant, List<VoeuDto> filieres, List<VoeuDto> voeux) {
    }

    // --- Rentrée ---

    /** precedente : l'année qu'on quitte. aPreparer : décisions validées sans dossier dans la nouvelle année. aAnnoncer : dossiers préparés dont la famille n'est pas prévenue. */
    public record RentreeDto(UUID anneeId, String annee, String precedente, int classes, int decisionsEnAttente, int sansDecision, int aPreparer, int dossiers, int valides, int aAnnoncer, LocalDateTime annonceeLe) {
    }

    /** cout : estimation pour les messages payants. */
    public record AnnonceRentreeDto(int familles, BigDecimal cout, boolean faite) {
    }

    // --- Anciens élèves ---

    public record AncienDto(UUID eleveId, String matricule, String eleve, String derniereClasse, String derniereAnnee, MotifSortie motif, LocalDate sortiLe, LocalDate accordLe, String accordPar, SituationAncien situation,
                            String details, String telephone, String email, LocalDate majLe) {
    }

    public record SituationsDto(long anciens, long suivis, java.util.Map<SituationAncien, Long> situations) {
    }

    public record SuiviSaisieDto(@NotNull(message = "Il faut l'accord de l'ancien élève, avec sa date.") @PastOrPresent LocalDate accordLe, @NotBlank @Size(max = 150) String accordPar, @NotNull SituationAncien situation,
                                 @Size(max = 255) String details, @Size(max = 30) String telephone, @Email @Size(max = 150) String email) {
    }
}
