package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.EcheanceDto;
import com.gestionscolaire.universite.web.FinanceDtos.OperationDto;
import com.gestionscolaire.universite.web.FinanceDtos.RemiseDto;
import com.gestionscolaire.universite.model.EtatAnnee;
import com.gestionscolaire.universite.model.EtatPiece;
import com.gestionscolaire.universite.model.LienGarant;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.model.TypeInscriptionUniversitaire;
import com.gestionscolaire.universite.model.TypePeriode;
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
import java.util.List;
import java.util.UUID;

/** Objets échangés pour les années, groupes, admissions et inscriptions. Montants en francs CFA. */
public final class ScolariteDto {

    /** Aucun montant ne dépasse cette borne : une saisie plus grande est une erreur de frappe. */
    private static final long MONTANT_MAX = 100_000_000L;

    private ScolariteDto() {
    }

    public record MotifDto(@NotBlank @Size(max = 500) String motif) {
    }

    // --- Années ---

    public record AnneeSaisieDto(@NotBlank @Size(max = 20) String libelle, @NotNull LocalDate dateDebut,
                                 @NotNull LocalDate dateFin) {
    }

    /** courante : année affichée par défaut dans les écrans communs (une seule), à ne pas confondre avec ouverte. */
    public record AnneeDto(UUID id, String libelle, LocalDate dateDebut, LocalDate dateFin, EtatAnnee etat,
                           boolean courante) {
    }

    public record PeriodeDto(@NotNull @Min(1) @Max(2) Integer semestre, @NotNull TypePeriode type,
                             @NotNull LocalDate debut, @NotNull LocalDate fin) {
    }

    public record CalendrierSaisieDto(@NotEmpty @Valid List<PeriodeDto> periodes) {
    }

    /** formationId absent : calendrier commun. */
    public record CalendrierDto(UUID formationId, String formationIntitule, List<PeriodeDto> periodes) {
    }

    /** manques : à corriger avant l'ouverture. avertissements : signalés sans bloquer. */
    public record AnneeDetailDto(AnneeDto annee, List<CalendrierDto> calendriers, List<String> manques,
                                 List<String> avertissements) {
    }

    public record TarifDto(@NotNull UUID formationId, @NotNull @Min(1) @Max(6) Integer niveau,
                           @NotNull @Min(0) @Max(MONTANT_MAX) Long montant,
                           @NotNull @Min(0) @Max(MONTANT_MAX) Long minimum, @Size(max = 60) String statut) {
    }

    public record RepriseDto(@NotNull UUID anneeSourceId) {
    }

    // --- Groupes ---

    public record GroupeSaisieDto(@NotNull UUID anneeId, @NotNull UUID formationId,
                                  @NotNull @Min(1) @Max(12) Integer semestre, @NotNull TypeGroupe type,
                                  @NotBlank @Size(max = 20) String code,
                                  @NotNull @Min(1) @Max(5000) Integer capacite) {
    }

    public record GroupeModificationDto(@NotBlank @Size(max = 20) String code,
                                        @NotNull @Min(1) @Max(5000) Integer capacite) {
    }

    public record GroupeDto(UUID id, UUID anneeId, UUID formationId, int semestre, TypeGroupe type, String code,
                            int capacite, int effectif) {
    }

    public record MembreDto(UUID inscriptionId, String matricule, String nom, String prenom, String derogation) {
    }

    /** sansGroupe : inscrits validés du niveau qui n'ont encore aucun groupe de ce type pour ce semestre. */
    public record GroupeDetailDto(GroupeDto groupe, List<MembreDto> membres, List<MembreDto> sansGroupe) {
    }

    /** derogation : motif exigé seulement si le groupe est complet. */
    public record AffectationDto(@NotNull UUID inscriptionId, @Size(max = 500) String derogation) {
    }

    public record RepartitionDto(@NotNull UUID anneeId, @NotNull UUID formationId,
                                 @NotNull @Min(1) @Max(12) Integer semestre, @NotNull TypeGroupe type) {
    }

    public record RepartitionResultatDto(int affectes, int sansPlace) {
    }

    // --- Admissions ---

    public record PieceDemandeeDto(UUID id, @NotBlank @Size(max = 120) String intitule, boolean obligatoire) {
    }

    /** Part de chaque critère, sur 100 ; seriesPreferees : séparées par des virgules. */
    public record ClassementDto(@NotNull @Min(0) @Max(100) Integer moyenne, @NotNull @Min(0) @Max(100) Integer mention,
                                @NotNull @Min(0) @Max(100) Integer serie, @NotNull @Min(0) @Max(100) Integer anciennete,
                                @Size(max = 300) String seriesPreferees) {
    }

    /** classement absent : les critères de la campagne ne changent pas ; la moyenne seule pour une nouvelle. */
    public record CampagneSaisieDto(@NotNull UUID anneeId, @NotNull UUID formationId,
                                    @NotNull @Min(1) @Max(6) Integer niveau, @NotNull LocalDate debut,
                                    @NotNull LocalDate fin, @NotNull @Min(1) @Max(100000) Integer capacite,
                                    @NotNull @Valid List<PieceDemandeeDto> pieces, boolean enLigne,
                                    @Valid ClassementDto classement) {
    }

    public record CampagneDto(UUID id, UUID anneeId, UUID formationId, String formationIntitule, int niveau,
                              LocalDate debut, LocalDate fin, int capacite, List<PieceDemandeeDto> pieces,
                              boolean enLigne, boolean ouverte, long brouillons, long aExaminer, long admis, long listeAttente,
                              long refuses, ClassementDto classement) {
    }

    /** matriculeExistant : le candidat a déjà été étudiant ici, son dossier est repris. */
    public record CandidatureSaisieDto(@NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom,
                                       LocalDate dateNaissance, @Size(max = 100) String lieuNaissance, Sexe sexe,
                                       @Size(max = 60) String nationalite, @Size(max = 30) String telephone,
                                       @Email @Size(max = 150) String email, @Size(max = 255) String adresse,
                                       @Size(max = 150) String garantNom, LienGarant garantLien,
                                       @Size(max = 30) String garantTelephone, @Size(max = 80) String diplome,
                                       @Size(max = 60) String diplomeNumero, @Size(max = 80) String diplomeSerie,
                                       Integer diplomeAnnee, @Size(max = 40) String diplomeMention,
                                       @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal diplomeMoyenne,
                                       @Size(max = 20) String matriculeExistant) {
    }

    /** rang : les ex æquo ont le même ; calcul : le détail des points, critère par critère. */
    public record CandidatureResumeDto(UUID id, String numero, String nom, String prenom, String telephone,
                                       BigDecimal diplomeMoyenne, String diplomeMention, StatutCandidature statut,
                                       boolean inscrit, boolean enLigne, int rang, BigDecimal points,
                                       List<String> calcul) {
    }

    public record PieceDeposeeDto(UUID pieceId, String intitule, boolean obligatoire, String nomFichier,
                                  EtatPiece etat, String motif) {
    }

    public record CandidatureDto(UUID id, String numero, StatutCandidature statut, CampagneDto campagne,
                                 CandidatureSaisieDto dossier, List<PieceDeposeeDto> pieces,
                                 /* Ce qui empêche encore l'envoi du dossier. */
                                 List<String> manques,
                                 String saisiePar, String decideePar, LocalDateTime decideeLe, String motifDecision,
                                 String equivalence, Integer creditsReconnus, LocalDateTime notifieeLe,
                                 UUID inscriptionId, boolean enLigne,
                                 /* Dossiers ressemblants : le candidat en ligne ne les voit pas, l'agent si. */
                                 List<DoublonDto> doublons) {
    }

    public record DoublonDto(String origine, String reference, String nom, String prenom, LocalDate dateNaissance,
                             String telephone) {
    }

    public record ControlePieceDto(@NotNull Boolean conforme, @Size(max = 500) String motif) {
    }

    public record DecisionDto(@NotNull StatutCandidature decision, @Size(max = 500) String motif,
                              @Size(max = 500) String equivalence, @Min(0) @Max(360) Integer creditsReconnus) {
    }

    // --- Inscriptions ---

    /** equivalence : la justification est une décision d'équivalence, qui autorise un saut de niveau. */
    public record ReinscriptionDto(@NotBlank @Size(max = 20) String matricule, @NotNull UUID anneeId,
                                   @NotNull UUID formationId, @NotNull @Min(1) @Max(6) Integer niveau,
                                   @NotBlank @Size(max = 500) String justification, boolean equivalence) {
    }

    public record InscriptionResumeDto(UUID id, UUID formationId, String formationIntitule, int niveau,
                                       String matricule, String nom, String prenom, TypeInscriptionUniversitaire type,
                                       StatutInscription statut, String statutTarif, CompteDto compte, Situation situation) {
    }

    /** Une page de 50 lignes au plus ; total : toutes celles qui répondent aux filtres. */
    public record InscriptionsDto(int total, List<InscriptionResumeDto> lignes) {
    }

    public record StatutTarifDto(@NotBlank @Size(max = 60) String statut) {
    }

    public record DerogationDto(@NotBlank @Size(max = 500) String motif, @NotNull LocalDate echeance) {
    }

    public record UeSuivieDto(UUID ueId, String code, String intitule, int credits, boolean obligatoire,
                              String groupeOption, boolean suivie, boolean reconnue, List<PrerequisManquantDto> prerequis) {
    }

    /** etat : NON_ACQUISE, INCONNUE ou EN_COURS (cf. ControlePrerequis). */
    public record PrerequisManquantDto(String code, String intitule, int semestre, String etat) {
    }

    /** Autorisation de suivre des UE sans leurs prérequis. */
    public record AutorisationPrerequisDto(@NotBlank @Size(max = 500) String motif) {
    }

    /** credits : ceux des UE suivies et des UE reconnues. */
    public record SemestreSuiviDto(int numero, int credits, int creditsAttendus, List<UeSuivieDto> ues) {
    }

    /** UE optionnelles retenues, tous semestres du niveau ; les UE obligatoires sont suivies d'office. */
    public record ChoixUeDto(@NotNull List<UUID> options) {
    }

    public record InscriptionDto(UUID id, String annee, LocalDate anneeFin, UUID anneeId, UUID formationId,
                                 String formationIntitule, int niveau, String promotionMaquette, UUID eleveId, String matricule, String nom,
                                 String prenom, LocalDate dateNaissance, String telephone, String email,
                                 UUID candidatureId, TypeInscriptionUniversitaire type, StatutInscription statut,
                                 LocalDate dateInscription, String justification, String statutTarif, long montant, long minimum, long verse, CompteDto compte,
                                 String derogationMotif, LocalDate derogationEcheance, String derogationPar,
                                 String valideePar, LocalDateTime valideeLe, String motifAnnulation,
                                 long avanceAilleurs, boolean echeancierPersonnel, List<EcheanceDto> echeances, List<OperationDto> versements, List<RemiseDto> remises,
                                 List<SemestreSuiviDto> semestres,
                                 List<GroupeDto> groupes, Situation situation, String nationalite,
                                 boolean prerequisBloquants, String prerequisMotif, LocalDateTime prerequisLe, String prerequisPar) {
    }

    public record NationaliteDto(@Size(max = 60) String nationalite) {
    }
}
