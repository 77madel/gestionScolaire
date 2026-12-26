package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.NiveauAssiduite;
import com.gestionscolaire.universite.model.StatutJustificatif;
import com.gestionscolaire.universite.model.StatutPresence;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Appel, assiduité et justificatifs échangés avec l'application. */
public final class PresenceDtos {

    private PresenceDtos() {
    }

    // --- Appel ---

    /** Séance du jour et son appel ; faitLe absent : l'appel n'est pas fait. L'enseignant fait l'appel de ouverture à limite ; ensuite, le personnel seul, avec un motif. */
    public record SeanceAppelDto(SeanceDto seance, LocalDateTime ouverture, LocalDateTime limite, LocalDateTime faitLe,
                                 int etudiants, int absents, int retards) {
    }

    /** statut absent : pas encore appelé. justifiee : l'absence est couverte par un justificatif accepté. */
    public record LigneAppelDto(UUID inscriptionId, String matricule, String nom, String prenom, StatutPresence statut,
                                Integer minutesRetard, LocalDateTime saisieLe, boolean justifiee) {
    }

    /** version : à renvoyer à l'enregistrement ; 0 si l'appel n'est pas fait. */
    public record FeuilleAppelDto(SeanceDto seance, LocalDateTime ouverture, LocalDateTime limite, int version,
                                  LocalDateTime faitLe, String faitPar, boolean modifiable, List<LigneAppelDto> lignes) {
    }

    public record LigneSaisieDto(@NotNull UUID inscriptionId, @NotNull StatutPresence statut, @Min(1) @Max(480) Integer minutesRetard) {
    }

    /** remplacer : écrase un appel modifié entre-temps. motif : exigé après la limite. saisiLe : heure de la saisie sur l'appareil, si l'appel a attendu la connexion. */
    public record AppelSaisieDto(int version, boolean remplacer, @Size(max = 500) String motif, LocalDateTime saisiLe,
                                 @NotEmpty @Size(max = 2000) List<@NotNull @Valid LigneSaisieDto> lignes) {
    }

    // --- Assiduité ---

    /** Seuils en % des heures prévues d'un cours, absences non justifiées ; absents : pas d'exclusion au règlement. */
    public record ReglagePresenceDto(@NotNull @Min(0) @Max(720) Integer delaiHeures, @Min(1) @Max(99) Integer seuilAlerte,
                                     @Min(2) @Max(100) Integer seuilExclusion) {
    }

    /**
     * Heures d'un étudiant. suivies : appel fait et étudiant non dispensé. taux : part des heures suivies où il était là,
     * absent tant qu'aucun appel ne le concerne.
     */
    public record HeuresPresenceDto(double suivies, double justifiees, double nonJustifiees, int retards, Integer taux) {
    }

    public record AssiduiteEcDto(UUID ecId, String code, String intitule, int semestre, int heuresPrevues,
                                 HeuresPresenceDto heures, NiveauAssiduite niveau) {
    }

    /** niveau : le plus grave de ses cours. */
    public record AssiduiteEtudiantDto(UUID inscriptionId, String matricule, String nom, String prenom, HeuresPresenceDto total,
                                       NiveauAssiduite niveau, List<AssiduiteEcDto> cours) {
    }

    public record AssiduiteSemestreDto(ReglagePresenceDto reglage, List<AssiduiteEtudiantDto> etudiants) {
    }

    /** Absence ou retard d'un étudiant. */
    public record AbsenceDto(UUID seanceId, String ec, LocalDateTime debut, LocalDateTime fin, StatutPresence statut,
                             Integer minutesRetard, boolean justifiee) {
    }

    public record MesAbsencesDto(ReglagePresenceDto reglage, List<AssiduiteEcDto> cours, List<AbsenceDto> absences,
                                 List<JustificatifDto> justificatifs) {
    }

    // --- Justificatifs ---

    /** seances : absences de l'étudiant que ces dates couvrent. */
    public record JustificatifDto(UUID id, UUID eleveId, String matricule, String nom, String prenom, LocalDate debut, LocalDate fin,
                                  String motif, String nomFichier, StatutJustificatif statut, LocalDateTime deposeLe,
                                  String decisionMotif, LocalDateTime decideLe, String decidePar, long seances) {
    }

    /** motif : exigé pour refuser, et pour revenir sur une décision. */
    public record DecisionJustificatifDto(@NotNull Boolean accepte, @Size(max = 500) String motif) {
    }
}
