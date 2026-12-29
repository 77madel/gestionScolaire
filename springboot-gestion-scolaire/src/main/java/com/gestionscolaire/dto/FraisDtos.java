package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Frais et caisse d'une école (cahier V2, § 4.10). */
public final class FraisDtos {

    private FraisDtos() {
    }

    // --- Tarifs ---

    /** Portée : un niveau, ou une filière de ce niveau, ou une classe. Les tranches découpent la scolarité ; sans tranche, elle est due en fin d'année. */
    public record TarifDto(UUID id, UUID niveauId, String niveau, UUID filiereId, String filiere, UUID classeId, String classe, @NotNull UUID anneeScolaireId,
                           @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 0) BigDecimal montantFraisInscription,
                           @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 0) BigDecimal montantScolariteAnnuelle,
                           @NotNull @Size(max = 20) List<@Valid AnnexeDto> annexes, @NotNull @Size(max = 24) List<@Valid TrancheDto> tranches) {
    }

    public record AnnexeDto(@NotNull TypePaiement type, @Size(max = 100) String libelle, @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal montant, LocalDate dateEcheance) {
    }

    public record TrancheDto(@NotBlank @Size(max = 100) String libelle, @NotNull LocalDate dateEcheance, @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal montant) {
    }

    public record EcheancierDto(@NotEmpty @Size(max = 24) List<@Valid TrancheDto> tranches) {
    }

    // --- Comptes ---

    public record LigneCompteDto(UUID eleveId, String nom, String prenom, String matricule, UUID classeId, String classe, BigDecimal du, BigDecimal paye, BigDecimal reste,
                                 BigDecimal exigible, int joursRetard, boolean sansTarif, boolean orienteEtat, BigDecimal resteOrganismes, boolean parti) {
    }

    // --- Réductions ---

    public record RemiseSaisieDto(@NotNull UUID inscriptionId, @NotNull TypeRemise type, @NotNull TypePaiement frais,
                                  @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal montant, @Size(max = 150) String organisme, @NotBlank @Size(max = 300) String motif) {
    }

    /** paye : ce que l'organisme a déjà versé. */
    public record RemiseDto(UUID id, UUID eleveId, String eleve, String classe, TypeRemise type, TypePaiement frais, BigDecimal montant, BigDecimal paye, String organisme, String motif,
                            StatutRemiseScolarite statut, String demandePar, LocalDateTime demandeLe, String decidePar, LocalDateTime decideLe, String reponse) {
    }

    /** fratrie : frères et sœurs inscrits la même année ; proposition : réduction prévue par l'école dans ce cas, 0 s'il n'y en a pas. */
    public record RemisesEleveDto(List<RemiseDto> remises, List<String> fratrie, BigDecimal proposition) {
    }

    public record MotifDto(@NotBlank(message = "Indiquez le motif.") @Size(max = 300) String motif) {
    }

    // --- Paiements ---

    /** type vide : la somme règle d'abord ce qui est dû depuis le plus longtemps, tous frais confondus. */
    public record EncaissementDto(@NotNull UUID eleveId, @NotNull UUID anneeScolaireId, TypePaiement type, @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal montant,
                                  @NotNull ModePaiement mode, @Size(max = 100) String reference, @NotNull @PastOrPresent LocalDate datePaiement, UUID priseEnChargeId) {
    }

    public record PartDto(TypePaiement type, BigDecimal montant) {
    }

    /** aRembourser : payé pour une inscription refusée, sans décision de la direction. */
    public record RecuDto(UUID id, UUID eleveId, String eleve, UUID anneeScolaireId, List<PartDto> parts, BigDecimal montant, ModePaiement mode, String reference, LocalDate datePaiement,
                          StatutPaiement statut, String numeroRecu, String encaissePar, String organisme, String annulationMotif, String annulationDemandeePar, LocalDateTime annulationDemandeeLe,
                          LocalDateTime annuleLe, Remboursement remboursement, String remboursementMotif, LocalDateTime remboursementLe) {
    }

    public record RemboursementDto(@NotNull Remboursement decision, ModePaiement mode, @NotBlank(message = "Indiquez le motif.") @Size(max = 300) String motif) {
    }

    /** Ce qui attend la direction. */
    public record ADeciderDto(List<RemiseDto> remises, List<RecuDto> annulations, List<RecuDto> remboursements, List<CaisseDto> caisses) {
    }

    /** Vérification d'un reçu sans compte : l'élève n'est nommé que par son prénom et son initiale. */
    public record RecuPublicDto(String ecole, String numero, LocalDate date, BigDecimal montant, String eleve, boolean valable, String raison) {
    }

    // --- Caisse ---

    public record TotalModeDto(ModePaiement mode, int nombre, BigDecimal montant) {
    }

    /** ecart : compté moins attendu. */
    public record CaisseDto(UUID id, UUID caissierId, String caissier, LocalDate jour, StatutCaisse statut, int nombre, BigDecimal attendu, BigDecimal compte, BigDecimal ecart, String justification,
                            LocalDateTime compteeLe, String valideePar, LocalDateTime valideeLe, String motifRenvoi) {
    }

    public record CaisseDetailDto(CaisseDto caisse, List<RecuDto> recus) {
    }

    /** aujourdhui : vide tant qu'aucune espèce n'est entrée. autres : ce que la personne a reçu aujourd'hui autrement qu'en espèces. aCompter : jours passés non comptés. */
    public record MaCaisseDto(LocalDate jour, CaisseDto aujourdhui, List<TotalModeDto> autres, List<CaisseDto> aCompter, List<CaisseDto> recentes) {
    }

    public record ComptageDto(@NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal compte, @Size(max = 300) String justification) {
    }

    // --- Réglages ---

    /** smsPret : l'envoi de SMS est réglé sur le serveur. */
    public record ReglageFraisDto(boolean rappelsActifs, @Min(1) @Max(30) int rappelAvantJours, @Min(1) @Max(60) int rappelApresJours, boolean confirmerPaiement, boolean comptageExige,
                                  @Min(0) @Max(100) int fratriePourcentage, boolean caisseSansInternet, boolean smsPret) {
    }
}
