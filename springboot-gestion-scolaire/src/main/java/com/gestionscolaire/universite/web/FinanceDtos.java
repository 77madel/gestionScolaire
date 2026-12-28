package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.TypeOperation;
import com.gestionscolaire.universite.model.TypeRemise;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Échanges des frais, paiements, caisses, remises et relances. */
public final class FinanceDtos {

    /** Un milliard de francs CFA : au-delà, c'est une faute de frappe. */
    static final long MONTANT_MAX = 1_000_000_000L;

    private FinanceDtos() {
    }

    // --- Compte d'un étudiant ---

    /** date : null pour aujourd'hui. avance : la personne déclare payer plus que ce qui reste dû. */
    public record VersementSaisieDto(@NotNull @Min(1) @Max(MONTANT_MAX) Long montant, @NotNull ModeVersement mode, @Size(max = 80) String reference,
                                     LocalDate date, boolean avance) {
    }

    /** annulation : motif, si ce versement a été annulé ; motif : celui d'une écriture inverse. */
    public record OperationDto(UUID id, String numero, TypeOperation type, long montant, ModeVersement mode, String reference, LocalDate dateOperation,
                               LocalDateTime date, String par, String motif, String annulation, boolean recu) {
    }

    /** etat : payé, à venir ou en retard se déduit de regle et de la date. */
    public record EcheanceDto(LocalDate date, long montant, long regle, boolean enRetard) {
    }

    public record EcheanceSaisieDto(@NotNull LocalDate date, @NotNull @Min(1) @Max(MONTANT_MAX) Long montant) {
    }

    public record EcheancierSaisieDto(@NotEmpty @Size(max = 24) @Valid List<EcheanceSaisieDto> echeances) {
    }

    /** frais moins remises = du ; du moins verse = reste, ou avance si l'étudiant a trop payé. */
    public record CompteDto(long frais, long remises, long du, long verse, long reste, long avance, long retard) {
    }

    // --- Bourses et remises ---

    public record RemiseDto(UUID id, UUID inscriptionId, String matricule, String nom, String prenom, String formation, int niveau, TypeRemise type,
                            Integer pourcentage, long montant, String organisme, String motif, String nomFichier, StatutRemise statut,
                            LocalDateTime saisieLe, String saisiePar, LocalDateTime decideeLe, String decideePar, String decisionMotif, boolean mienne) {
    }

    // --- Espace de l'étudiant (PR-20) ---

    public record MonCompteDto(UUID inscriptionId, String annee, String formation, int niveau, CompteDto compte, List<RemiseCourteDto> remises,
                               List<EcheanceDto> echeances, List<OperationDto> operations) {
    }

    public record RemiseCourteDto(TypeRemise type, String organisme, long montant) {
    }

    // --- Vérification d'un reçu ---

    public record RecuPublicDto(boolean valide, String universite, String numero, String nom, String prenom, String formation, String annee, long montant,
                                LocalDate date) {
    }

    // --- Caisse ---

    public record OuvertureCaisseDto(@NotNull @Min(0) @Max(MONTANT_MAX) Long fond) {
    }

    public record FermetureCaisseDto(@NotNull @Min(0) @Max(MONTANT_MAX) Long compte, @Size(max = 500) String explication) {
    }

    public record TotalModeDto(ModeVersement mode, int nombre, long montant) {
    }

    /** attendu : espèces qui doivent se trouver dans la caisse. ecart : compté moins attendu, null tant qu'elle est ouverte. */
    public record CaisseDto(UUID id, String caissier, LocalDate jour, long fond, LocalDateTime ouverteLe, LocalDateTime fermeeLe, String fermeePar,
                            long attendu, Long compte, Long ecart, String explication, List<TotalModeDto> totaux) {
    }

    public record LigneCaisseDto(String numero, LocalDateTime heure, TypeOperation type, String etudiant, ModeVersement mode, String reference, long montant) {
    }

    public record CaisseDetailDto(CaisseDto caisse, List<LigneCaisseDto> lignes) {
    }

    /** ouverte : null si aucune caisse n'est ouverte. fermeeAujourdhui : elle ne se rouvre pas. */
    public record MaCaisseDto(boolean exigee, boolean fermeeAujourdhui, CaisseDetailDto ouverte) {
    }

    // --- Rapprochement mobile et bancaire ---

    public enum EtatRapprochement { RAPPROCHE, ECART, A_ATTRIBUER, ECARTE }

    /** etudiant : celui du reçu, sinon celui du matricule porté sur le relevé. enregistre : montant du reçu qui porte cette référence. */
    public record PaiementMobileDto(UUID id, String reference, long montant, LocalDate jour, String telephone, String libelle, String matricule, EtatRapprochement etat,
                                    String etudiant, String recu, Long enregistre, String motifEcart) {
    }

    /** absents : reçus dont la référence n'est sur aucun relevé couvrant leur date. */
    public record RapprochementDto(List<PaiementMobileDto> lignes, List<RecuMobileDto> absents) {
    }

    public record RecuMobileDto(String recu, String reference, long montant, LocalDate jour, String etudiant) {
    }

    public record RejetDto(int ligne, String motif) {
    }

    public record ImportMobileDto(int nouvelles, int dejaConnues, List<RejetDto> rejets) {
    }

    public record AttributionDto(@NotBlank @Size(max = 20) String matricule) {
    }

    // --- Situation, relances ---

    public record LigneSituationDto(UUID inscriptionId, String matricule, String nom, String prenom, UUID formationId, String formation, int niveau,
                                    StatutInscription statut, Situation situation, CompteDto compte, LocalDate retardDepuis, LocalDateTime derniereRelance, int relances) {
    }

    public enum FiltreSituation {
        TOUS, RETARD, RESTE, AVANCE
    }

    /** total et formations : toute l'année. nombre : lignes qui répondent aux filtres, dont une page de 50 au plus est donnée. */
    public record SituationFinanciereDto(CompteDto total, Map<UUID, String> formations, int nombre, List<LigneSituationDto> lignes) {
    }

    public record RelanceSaisieDto(@NotEmpty @Size(max = 200) List<UUID> inscriptionIds) {
    }

    /** sansContact : ni compte, ni adresse e-mail. ignores : plus rien en retard, ou étudiant sorti. */
    public record RelanceResultatDto(int envoyees, int sansContact, int ignores) {
    }

    // --- Réglages ---

    public record ReglageFinanceDto(@NotEmpty @Size(max = 15) List<@NotBlank @Size(max = 60) String> statuts, boolean caisseExigee,
                                    boolean relanceAuto, @NotNull @Min(0) @Max(365) Integer relanceDelai, @NotNull @Min(1) @Max(365) Integer relanceFrequence,
                                    
                                    @NotBlank @Size(max = 10) String journal, @NotBlank @Size(max = 20) String compteEtudiants,
                                    @NotBlank @Size(max = 20) String compteEspeces, @NotBlank @Size(max = 20) String compteMobileMoney,
                                    @NotBlank @Size(max = 20) String compteVirement, @NotBlank @Size(max = 20) String compteCheque) {
    }

    public record TrancheDto(@NotNull LocalDate echeance, @NotNull @Min(1) @Max(100) Integer part) {
    }

    public record TranchesDto(@NotNull @Size(max = 24) @Valid List<TrancheDto> tranches) {
    }

    // --- Export comptable ---

    /** encaisse : versements moins annulations de la période, égal au total exporté. */
    public record EncaissementsDto(int operations, long encaisse, List<TotalModeDto> totaux) {
    }
}
