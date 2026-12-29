package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.model.enums.StatutEmploiDuTemps;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.Vacation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Emploi du temps des écoles : horaires, disponibilités, versions, contrôle et changements ponctuels. */
public final class EdtDtos {

    private EdtDtos() {
    }

    public record PlageDto(@NotNull JourSemaine jour, @NotNull LocalTime debut, @NotNull LocalTime fin) {
    }

    /** cycle vide : toute l'école. */
    public record GrilleDto(UUID id, Cycle cycle, @NotNull Vacation vacation, @NotNull @Min(20) @Max(240) Integer dureeMinutes, @NotEmpty List<@Valid PlageDto> plages) {
    }

    public record DisponibiliteDto(@NotNull JourSemaine jour, @NotNull LocalTime debut, @NotNull LocalTime fin, @NotNull Boolean disponible) {
    }

    public record VersionDto(UUID id, int version, StatutEmploiDuTemps statut, LocalDate dateEffet, LocalDate finEffet, boolean enVigueur, LocalDateTime publieLe, String publiePar, long cours) {
    }

    /** codeRegroupement : le même pour les classes réunies dans un seul cours. */
    public record CoursDto(UUID id, UUID classeId, String classe, UUID matiereId, String matiere, UUID enseignantId, String enseignant, UUID salleId, String salle,
                           JourSemaine jour, LocalTime debut, LocalTime fin, String codeRegroupement) {
    }

    /** Si la classe est réunie à d'autres pour cette matière, le cours vaut pour toutes. */
    public record CoursSaisieDto(@NotNull UUID classeId, @NotNull UUID matiereId, @NotNull UUID enseignantId, @NotNull UUID salleId,
                                 @NotNull JourSemaine jour, @NotNull LocalTime debut, @NotNull LocalTime fin) {
    }

    /** grave : à corriger avant de publier, ou qui empêche de tout placer. */
    public record ProblemeDto(boolean grave, String sujet, String probleme, String solution) {
    }

    /** Cours pas encore placés. */
    public record ManqueDto(List<UUID> classeIds, String classe, UUID matiereId, String matiere, UUID enseignantId, String enseignant, int prevus, int places) {
    }

    public record ControleDto(List<ProblemeDto> problemes, List<ManqueDto> manques) {
    }

    /** classeIds vide : toute l'école. recommencer : les cours déjà placés de ces classes sont refaits. */
    public record GenerationDto(List<UUID> classeIds, boolean recommencer) {
    }

    public record ResultatGenerationDto(int demandes, int places, ControleDto controle) {
    }

    public record PublicationDto(@NotNull LocalDate dateEffet, boolean accepterManques) {
    }

    // --- Changements ponctuels ---

    public record CandidatDto(UUID enseignantId, String enseignant, boolean competent, boolean connaitLaClasse, int coursCeJour) {
    }

    /** Un cours de l'enseignant absent, et ceux qui sont libres à cette heure. */
    public record CoursTouchesDto(UUID creneauId, LocalDate date, String classe, String matiere, LocalTime debut, LocalTime fin, String salle, UUID remplacantId, List<CandidatDto> candidats) {
    }

    /** remplacantId vide : le cours n'a pas lieu. */
    public record ChoixDto(@NotNull UUID creneauId, @NotNull LocalDate date, UUID remplacantId) {
    }

    public record AbsenceEnseignantDto(@NotNull UUID enseignantId, @NotNull LocalDate debut, @NotNull LocalDate fin, @Size(max = 255) String motif, @NotEmpty List<@Valid ChoixDto> cours) {
    }

    public record DeplacementDto(@NotNull UUID creneauId, @NotNull LocalDate date, @NotNull LocalDate nouvelleDate, @NotNull LocalTime debut, @NotNull LocalTime fin, @NotNull UUID salleId,
                                 @Size(max = 255) String motif) {
    }

    public record ModificationDto(UUID id, TypeAbsence type, UUID creneauId, LocalDate date, String classe, String matiere, LocalTime debut, LocalTime fin, String enseignant, String remplacant,
                                  LocalDate nouvelleDate, LocalTime nouveauDebut, LocalTime nouvelleFin, String nouvelleSalle, String motif) {
    }
}
