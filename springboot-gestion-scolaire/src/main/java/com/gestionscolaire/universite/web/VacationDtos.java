package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.EtapeHeure;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.StatutEnseignant;
import com.gestionscolaire.universite.model.StatutEtatVacation;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.model.TypePieceEnseignant;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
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
import java.util.Map;
import java.util.UUID;

/** Dossiers des enseignants, contrats, heures et états de vacation échangés avec l'application. */
public final class VacationDtos {

    private VacationDtos() {
    }

    // --- Réglage ---

    /** heuresDues : service de l'année, au-delà duquel les heures se paient ; absent, il n'est pas fixé. */
    public record RegleServiceDto(@NotNull StatutEnseignant statut, @Min(0) @Max(2000) Integer heuresDues, @Min(1) @Max(2000) Integer heuresMax, boolean contratExige,
                                  @NotNull @DecimalMin("0") @DecimalMax("99") @Digits(integer = 2, fraction = 2) BigDecimal retenue,
                                  @NotNull @Size(max = 6) List<@NotNull TypePieceEnseignant> pieces) {
    }

    /** Poids : ce que vaut une heure dans le service, en %. */
    public record ReglageVacationDto(@Min(1) @Max(300) int poidsCm, @Min(1) @Max(300) int poidsTd, @Min(1) @Max(300) int poidsTp, @Min(1) @Max(365) int alerteJours,
                                     @NotNull @Size(min = 3, max = 3) List<@NotNull @Valid RegleServiceDto> statuts) {
    }

    /** Sans grade ou sans type, le prix vaut pour tous. */
    public record TauxDto(UUID id, @Size(max = 100) String grade, TypeGroupe type, @Min(1) @Max(1_000_000) int montant, @NotNull LocalDate depuis) {
    }

    // --- Service d'un enseignant ---

    /** En heures. validees comprend les heures déjà approuvées. */
    public record VolumesDto(double prevues, double faites, double validees, double approuvees) {
    }

    /** service : heures prévues comptées avec le poids de chaque type ; manquantes et alerteContrat sont absents pour qui ne gère pas les dossiers. */
    public record EnseignantServiceDto(UUID id, String nom, String matricule, String specialite, String telephone, String email, boolean actif, StatutEnseignant statut,
                                       String grade, VolumesDto volumes, double service, double serviceApprouve, Integer heuresDues, Integer heuresMax,
                                       List<TypePieceEnseignant> manquantes, String alerteContrat) {
    }

    public record LigneServiceDto(String ecCode, String ecIntitule, TypeGroupe type, List<String> groupes, String derogation, VolumesDto volumes) {
    }

    public record DossierDto(@NotNull StatutEnseignant statut, @Size(max = 100) String grade, @Size(max = 200) String diplome, @Size(max = 150) String organisme,
                             @Size(max = 200) String adresse, @Size(max = 200) String paiement, @Min(0) @Max(2000) Integer heuresDues,
                             @Min(1) @Max(2000) Integer heuresMax) {
    }

    public record PieceEnseignantDto(UUID id, TypePieceEnseignant type, String nom, LocalDateTime deposeeLe) {
    }

    /** heuresPayees : déjà dans un état de vacation. */
    public record ContratDto(UUID id, String numero, String objet, LocalDate debut, LocalDate fin, Integer heures, double heuresPayees, Integer taux, String fichier,
                             LocalDate arreteLe, String motif, boolean enCours, boolean finProche, boolean supprimable) {
    }

    public record ContratSaisieDto(@NotBlank @Size(max = 300) String objet, @NotNull LocalDate debut, LocalDate fin, @Min(1) @Max(5000) Integer heures,
                                   @Min(1) @Max(1_000_000) Integer taux) {
    }

    public record ArretContratDto(@NotNull LocalDate dernierJour, @NotBlank @Size(max = 500) String motif) {
    }

    /** dossier, pieces, contrats et etats sont absents pour qui ne gère pas les dossiers. */
    public record FicheEnseignantDto(EnseignantServiceDto enseignant, List<LigneServiceDto> lignes, DossierDto dossier, List<PieceEnseignantDto> pieces,
                                     List<ContratDto> contrats, List<EtatVacationDto> etats) {
    }

    // --- Heures ---

    /** appel et cahier : traces de la séance, pour aider celui qui contrôle. */
    public record HeureDto(SeanceDto seance, EtapeHeure etape, boolean appel, boolean cahier, LocalDateTime valideeLe, String valideePar, LocalDateTime approuveeLe,
                           String approuveePar, String etat) {
    }

    /** heures : les 300 premières de l'étape demandée ; nombres : toutes, par étape. */
    public record HeuresDto(Map<EtapeHeure, Long> nombres, List<HeureDto> heures) {
    }

    public record SelectionHeuresDto(@NotEmpty @Size(max = 300) List<@NotNull UUID> seances) {
    }

    public record RenvoiHeuresDto(@NotEmpty @Size(max = 300) List<@NotNull UUID> seances, @NotBlank @Size(max = 300) String motif) {
    }

    // --- États de vacation ---

    /** service : minutes comptées dans le service dû ; payees : minutes payées. */
    public record LigneEtatDto(LocalDateTime debut, LocalDateTime fin, String ecCode, String ecIntitule, TypeGroupe type, List<String> groupes, String contrat,
                               int service, int payees, int taux, long montant) {
    }

    /** Une heure approuvée qui ne peut pas être payée, et pourquoi. */
    public record BlocageDto(LocalDateTime debut, String ecIntitule, TypeGroupe type, String motif) {
    }

    /** probleme : empêche tout calcul pour cet enseignant. */
    public record ApercuEtatDto(UUID enseignantId, String enseignant, StatutEnseignant statut, String probleme, List<LigneEtatDto> lignes, List<BlocageDto> blocages,
                                long brut, BigDecimal tauxRetenue, long retenue, long net) {
    }

    public record EtatSaisieDto(@NotNull UUID annee, @NotNull UUID enseignant, @NotNull LocalDate jusquAu) {
    }

    public record EtatVacationDto(UUID id, String numero, UUID enseignantId, String enseignant, LocalDate jusquAu, StatutEtatVacation statut, long brut,
                                  BigDecimal tauxRetenue, long retenue, long net, LocalDateTime creeLe, String creePar, LocalDate payeLe, String payePar,
                                  ModeVersement mode, String reference, String motif) {
    }

    public record EtatDetailDto(EtatVacationDto etat, List<LigneEtatDto> lignes) {
    }

    public record PaiementEtatDto(@NotNull LocalDate payeLe, @NotNull ModeVersement mode, @Size(max = 100) String reference) {
    }

    public record MotifDto(@NotBlank @Size(max = 500) String motif) {
    }
}
