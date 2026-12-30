package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.*;
import java.util.List;
import java.util.UUID;

/** Appel, suivi des absences et jours sans cours d'une école. */
public final class AbsencesDtos {

    private AbsencesDtos() {
    }

    public record JourNonTravailleDto(UUID id, @NotNull LocalDate debut, @NotNull LocalDate fin, @NotNull TypeJourNonTravaille type, @NotBlank @Size(max = 100) String libelle) {
    }

    public record ReglageAbsenceDto(@NotNull Boolean messagesActifs, @NotNull Boolean messagesRetard, @NotNull @Min(0) @Max(240) Integer delaiCorrection,
                                    @NotNull Boolean rappelsActifs, @NotNull @Min(5) @Max(120) Integer rappelMinutes, @NotNull @Min(5) @Max(240) Integer signalementMinutes,
                                    @NotNull Boolean demiJourneeCycle1, @NotNull @Min(1) @Max(100) Integer decrochageAbsences, @NotNull @Min(1) @Max(20) Integer decrochageBaisse) {
    }

    /** Un élève absent ou en retard ; les autres sont présents. */
    public record MarqueDto(@NotNull UUID eleveId, @NotNull TypeAbsence type, @Min(1) @Max(240) Integer minutes, @Size(max = 255) String motif) {
    }

    public record AppelFaitDto(int version, LocalDateTime faitLe, String faitPar, List<MarqueDto> marques) {
    }

    /** creneauId vide : appel de la demi-journée. appel vide : pas encore fait. */
    public record CoursAppelDto(UUID classeId, String classe, UUID creneauId, LocalDate date, DemiJournee demiJournee, LocalTime debut, LocalTime fin,
                                String matiere, String enseignant, String salle, AppelFaitDto appel) {
    }

    public record EleveAppelDto(UUID id, String nom, String prenom) {
    }

    public record ClasseAppelDto(UUID classeId, List<EleveAppelDto> eleves) {
    }

    /** Tout ce qu'il faut pour faire l'appel, même sans réseau ensuite. */
    public record AppelsDto(List<CoursAppelDto> cours, List<ClasseAppelDto> classes, List<JourNonTravailleDto> fermes) {
    }

    /** version : celle que l'appareil connaissait, 0 si aucune. remplacer : la personne a vu l'autre saisie et garde la sienne. */
    public record AppelSaisiDto(@NotNull UUID classeId, UUID creneauId, @NotNull LocalDate date, @NotNull DemiJournee demiJournee, @NotNull List<@Valid MarqueDto> marques,
                                @NotNull Integer version, LocalDateTime saisiLe, boolean remplacer) {
    }

    /** conflit : quelqu'un d'autre a déjà fait cet appel autrement ; rien n'a été changé, appel montre sa saisie. */
    public record ResultatAppelDto(boolean conflit, AppelFaitDto appel) {
    }

    /** Élève absent ce jour-là, avec ses cours manqués. */
    public record AbsentDto(UUID eleveId, String eleve, String classe, int absences, int retards, StatutJustification statut, String detail) {
    }

    public record JourneeDto(LocalDate date, String ferme, List<CoursAppelDto> cours, List<AbsentDto> absents, int messagesEnAttente) {
    }

    public record JustificatifDto(UUID absenceId, UUID eleveId, String eleve, LocalDate date, int cours, TypeMotifAbsence typeMotif, String motif, boolean fichier, LocalDateTime recuLe) {
    }

    public record MessageAValiderDto(UUID id, String eleve, String responsable, LocalDate date, String contenu) {
    }

    public record SeuilAtteintDto(UUID eleveId, String eleve, String classe, long absences, long retards) {
    }

    public record RisqueDto(UUID eleveId, String eleve, String classe, String raison) {
    }

    public record ATraiterDto(List<JustificatifDto> justificatifs, List<MessageAValiderDto> messages, LocalDate debutPeriode, LocalDate finPeriode, List<SeuilAtteintDto> seuils, List<RisqueDto> risques) {
    }

    public record DecisionJustificatifDto(@NotNull Boolean accepte, @Size(max = 255) String motif) {
    }

    public record DecisionMessagesDto(@NotEmpty List<UUID> ids, @NotNull Boolean envoyer) {
    }
}
