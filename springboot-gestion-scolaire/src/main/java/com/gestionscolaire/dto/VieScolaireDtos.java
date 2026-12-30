package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutFait;
import com.gestionscolaire.model.enums.StatutSignalement;
import com.gestionscolaire.model.enums.TypeBillet;
import com.gestionscolaire.model.enums.TypeFait;
import com.gestionscolaire.model.enums.TypeSanction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Cahier de textes, discipline, billets, signalements et manuels. */
public final class VieScolaireDtos {

    private VieScolaireDtos() {
    }

    // --- Cahier de textes ---

    public record LeconDto(UUID id, String classe, UUID matiereId, String matiere, String enseignant, LocalDate date, String contenu, String devoirs, LocalDate devoirsPourLe, Integer avancement) {
    }

    /** Un cours de l'enseignant ; lecon vide : le cahier n'est pas rempli. dernier : dernier avancement noté. */
    public record CoursCahierDto(UUID classeId, String classe, UUID matiereId, String matiere, LocalDate date, LeconDto lecon, Integer dernier) {
    }

    public record LeconSaisieDto(@NotNull UUID classeId, @NotNull UUID matiereId, @NotNull @PastOrPresent LocalDate date, @NotBlank @Size(max = 4000) String contenu, @Size(max = 2000) String devoirs, LocalDate devoirsPourLe,
                                 @Min(0) @Max(100) Integer avancement) {
    }

    /** prevu et avancement en pour cent du programme ; avancement vide : l'enseignant n'a rien noté. */
    public record SuiviCahierDto(UUID classeId, String classe, UUID niveauId, UUID matiereId, String matiere, String enseignant, long lecons, LocalDate derniere, Integer avancement, int prevu) {
    }

    public record ProgressionDto(UUID periodeId, String periode, @Min(0) @Max(100) Integer pourcentage) {
    }

    public record ProgressionSaisieDto(@NotNull UUID niveauId, @NotNull UUID matiereId, @NotNull List<@Valid ProgressionDto> periodes) {
    }

    // --- Discipline ---

    /** decideeLe vide : la direction doit encore la valider. */
    public record SanctionDto(UUID id, TypeSanction type, LocalDate dateDebut, LocalDate dateFin, String detail, LocalDateTime decideeLe, String decideePar, LocalDateTime familleInformeeLe) {
    }

    public record FaitDto(UUID id, UUID eleveId, String eleve, String classe, LocalDate date, TypeFait type, String motif, String description, StatutFait statut, String auteur, LocalDateTime familleInformeeLe, List<SanctionDto> sanctions) {
    }

    /** informer : prévenir la famille, si le fait est traité tout de suite. */
    public record FaitSaisiDto(@NotNull UUID eleveId, @NotNull @PastOrPresent LocalDate date, @NotNull TypeFait type, @NotBlank @Size(max = 255) String motif, @Size(max = 2000) String description, boolean informer) {
    }

    public record SuiteFaitDto(@NotNull StatutFait statut, boolean informer) {
    }

    public record SanctionSaisieDto(@NotNull TypeSanction type, @NotNull LocalDate dateDebut, LocalDate dateFin, @Size(max = 255) String detail, boolean informer) {
    }

    public record AvisSanctionDto(boolean accepter, boolean informer) {
    }

    public record ConseilDisciplineDto(UUID eleveId, String eleve, String classe, long incidents, long absences, List<String> sanctions, List<String> raisons) {
    }

    // --- Billets ---

    public record BilletDto(UUID id, UUID eleveId, String eleve, String classe, TypeBillet type, LocalDateTime dateHeure, String motif, String emisPar) {
    }

    public record BilletSaisiDto(@NotNull UUID eleveId, @NotNull TypeBillet type, @Size(max = 255) String motif) {
    }

    // --- Entrées ---

    /** Le code lu sur la carte, ou toute l'adresse que porte le QR code. */
    public record CarteLueDto(@NotBlank @Size(max = 500) String code) {
    }

    /** refus : la carte n'est plus valable et rien n'est noté. deja : l'élève était déjà entré à cette heure. */
    public record EntreeLueDto(UUID eleveId, String nom, String prenom, boolean photo, String classe, String refus, boolean deja, LocalTime heure, LocalTime premierCours, int retard) {
    }

    /** retard en minutes après le premier cours de sa classe. */
    public record EntreeDto(UUID eleveId, String eleve, String classe, LocalTime heure, int retard) {
    }

    /** Entré, puis marqué absent à un cours qui commençait après. */
    public record AbsentEntreDto(UUID eleveId, String eleve, String classe, LocalTime heure, String cours) {
    }

    public record EntreesDto(List<EntreeDto> entrees, List<AbsentEntreDto> absents, long attendus) {
    }

    // --- Signalements ---

    /** personne vide : l'école n'a désigné personne. recus : seulement pour cette personne. */
    public record AccueilSignalementDto(String personne, String telephone, boolean destinataire) {
    }

    public record SignalementSaisiDto(@NotBlank @Size(min = 10, max = 4000, message = "Écrivez entre 10 et 4000 caractères.") String contenu, boolean avecMonNom) {
    }

    public record SignalementDto(UUID id, LocalDate recuLe, String contenu, String suivi, StatutSignalement statut) {
    }

    public record SuiviSignalementDto(@NotNull StatutSignalement statut, @Size(max = 4000) String suivi) {
    }

    // --- Manuels ---

    public record PretManuelDto(UUID id, UUID eleveId, String eleve, String classe, String titre, String numero, LocalDate datePret, LocalDate retourPrevu, LocalDate dateRetour, String etatRetour, boolean enRetard) {
    }

    public record ExemplairePreteDto(@NotNull UUID eleveId, @NotBlank @Size(max = 30) String numero) {
    }

    public record PretSaisiDto(@NotBlank @Size(max = 150) String titre, LocalDate retourPrevu, @NotEmpty(message = "Écrivez au moins un numéro d'exemplaire.") List<@Valid ExemplairePreteDto> exemplaires) {
    }

    public record RetourManuelsDto(@NotEmpty(message = "Choisissez au moins un manuel.") List<@NotNull UUID> prets, @Size(max = 100) String etat) {
    }

    // --- Réglages et familles ---

    public record PersonneDto(UUID id, String nom) {
    }

    public record ReglageVieScolaireDto(UUID referentId, @NotNull @Min(1) @Max(50) Integer incidentsConseil, boolean sanctionsParDirection, @NotNull @Min(1) @Max(365) Integer alerteContratJours, List<PersonneDto> personnel) {
    }

    /** Ce que la famille voit : seulement ce qui est décidé. */
    public record VieScolaireFamilleDto(List<FaitDto> faits, List<BilletDto> billets, List<PretManuelDto> manuels) {
    }
}
