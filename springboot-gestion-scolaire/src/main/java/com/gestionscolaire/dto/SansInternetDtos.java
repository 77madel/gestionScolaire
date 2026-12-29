package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutNote;
import com.gestionscolaire.model.enums.TypePaiement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Travail sans internet : ce que l'appareil garde d'avance, et ce qu'il envoie au retour du réseau. */
public final class SansInternetDtos {

    private SansInternetDtos() {
    }

    // --- Notes ---

    /** Les élèves ne sont écrits qu'une fois par classe : la copie de l'appareil reste petite. */
    public record FeuillesDto(List<ClasseFeuilleDto> classes, List<FeuilleDto> feuilles) {
    }

    public record ClasseFeuilleDto(UUID id, String nom, List<EleveFeuilleDto> eleves) {
    }

    public record EleveFeuilleDto(UUID id, String matricule, String nom, String prenom) {
    }

    /** Case d'une feuille de notes ; une case vide n'est pas envoyée. valeur : seulement si l'élève est noté. */
    public record CelluleDto(@NotNull StatutNote statut, @PositiveOrZero @Digits(integer = 3, fraction = 2, message = "Deux chiffres au plus après la virgule.") BigDecimal valeur) {

        @AssertTrue(message = "Une note a une valeur ; une absence n'en a pas.")
        @com.fasterxml.jackson.annotation.JsonIgnore
        public boolean isCoherente() {
            return statut == null || (statut == StatutNote.NOTE) == (valeur != null);
        }
    }

    /** ouverte : les notes se saisissent encore, jusqu'à la date limite. */
    public record FeuilleDto(UUID id, UUID classeId, UUID matiereId, String matiere, UUID periodeId, String periode, String type, LocalDate date, String libelle, BigDecimal bareme, BigDecimal coefficient,
                             LocalDate limite, boolean ouverte, Map<UUID, CelluleDto> notes) {
    }

    /** avant : la case vue par la personne au moment d'écrire ; vide : aucune note. note vide : la note est retirée. */
    public record NoteSaisieDto(@NotNull UUID eleveId, @Valid CelluleDto avant, @Valid CelluleDto note) {
    }

    /** remplacer : la personne a vu l'autre note et garde la sienne. */
    public record FeuilleSaisieDto(@NotEmpty @Size(max = 300) List<@NotNull @Valid NoteSaisieDto> notes, boolean remplacer) {
    }

    /** motif : la note ne peut pas entrer, même en remplaçant l'autre. */
    public record ConflitNoteDto(UUID eleveId, CelluleDto actuelle, String par, LocalDateTime le, String motif) {
    }

    public record FeuilleEnregistreeDto(FeuilleDto feuille, List<ConflitNoteDto> conflits) {
    }

    /** Notes lues dans un classeur : elles remplissent l'écran, et rien n'est enregistré. */
    public record NotesLuesDto(Map<UUID, CelluleDto> notes, List<String> erreurs) {
    }

    // --- Caisse ---

    public record PosteDemandeDto(@NotNull UUID appareil, @NotBlank @Size(max = 100) String nom) {
    }

    /** De quoi encaisser des espèces pendant plusieurs jours. eleves : vide si l'école a fermé la caisse sans internet. */
    public record PreparationCaisseDto(boolean ouverte, String serie, int dernier, String ecole, String adresse, String telephone, UUID anneeScolaireId, String annee, List<EleveCaisseDto> eleves) {
    }

    /** sansTarif : le frais payé est à choisir. */
    public record EleveCaisseDto(UUID id, String matricule, String nom, String prenom, String classe, BigDecimal reste, boolean sansTarif, boolean enAttente) {
    }

    /** inscriptionAttendue : fiche saisie sans réseau, quand l'élève n'est pas encore connu du serveur. */
    public record RecuEnvoyeDto(@NotNull UUID id, @NotNull UUID appareil, @Positive int numero, UUID eleveId, UUID inscriptionAttendue, @NotBlank @Size(max = 210) String eleveNom,
                                @NotNull UUID anneeScolaireId, TypePaiement type, @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal montant, @NotNull LocalDateTime saisiLe) {

        @AssertTrue(message = "Choisissez l'élève.")
        public boolean isEleveConnu() {
            return eleveId != null || inscriptionAttendue != null;
        }
    }

    public record RecuSansInternetDto(UUID id, String numeroRecu, String eleve, UUID eleveId, BigDecimal montant, LocalDateTime saisiLe, UUID saisiParId, String saisiPar, String statut, String motif,
                                      UUID paiementId) {
    }

    /** montant : ce qui est vraiment dû quand la famille a trop versé ; le reste lui est rendu. */
    public record ReprendreRecuDto(@Positive @Digits(integer = 8, fraction = 0) BigDecimal montant, TypePaiement type) {
    }

    /** manquants : numéros sautés dans la série, donc jamais arrivés. */
    public record PosteCaisseDto(UUID id, String serie, String nom, int dernier, List<Integer> manquants) {
    }

    public record SuiviCaisseDto(List<RecuSansInternetDto> aVerifier, List<PosteCaisseDto> postes) {
    }

    // --- Inscriptions ---

    public record ClasseInscriptionDto(UUID id, String nom, UUID niveauId, String niveau) {
    }

    public record PreparationInscriptionDto(UUID anneeScolaireId, String annee, List<ClasseInscriptionDto> classes) {
    }

    /** eleveId : élève déjà enregistré, reconnu par la personne. nouveau : elle a vu les ressemblances, c'est bien un autre élève. */
    public record FicheSaisieDto(@NotNull UUID id, @NotNull LocalDateTime saisiLe, @NotNull UUID classeId, UUID eleveId, boolean nouveau, @NotNull @Valid PreinscriptionDtos.DemandeDto fiche) {
    }

    /** doublons : l'élève existe peut-être déjà, rien n'est enregistré. */
    public record FicheEnregistreeDto(UUID eleveId, UUID inscriptionId, List<DoublonDtos.RessemblanceDto> doublons) {
    }
}
