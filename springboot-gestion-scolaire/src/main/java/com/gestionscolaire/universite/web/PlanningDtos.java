package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.model.TypeGroupe;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Emploi du temps, affectations et contraintes échangés avec l'application. */
public final class PlanningDtos {

    private PlanningDtos() {
    }

    // --- Séances ---

    public record GroupeSeanceDto(UUID id, TypeGroupe type, String code, UUID formationId, int semestre) {
    }

    /** alertes : la séance ne respecte plus une contrainte posée après elle (jour férié, indisponibilité, calendrier). */
    public record SeanceDto(UUID id, UUID serieId, UUID ecId, String ecCode, String ecIntitule, TypeGroupe type,
                            UUID enseignantId, String enseignant, UUID salleId, String salle, List<GroupeSeanceDto> groupes,
                            LocalDateTime debut, LocalDateTime fin, StatutSeance statut, boolean publiee, String remplacement,
                            String motif, LocalDateTime rattrape, LocalDateTime rattrapeeLe, List<String> alertes) {
    }

    /** periode : cours du semestre demandé ; absente si le calendrier ne la donne pas. */
    public record PlanningDto(List<SeanceDto> seances, List<JourFerieDto> joursFeries, PeriodeCoursDto periode, long aPublier) {
    }

    /** Ce qui est affiché : un semestre d'une formation (et un groupe), un enseignant ou une salle. */
    public record FiltrePlanningDto(@NotNull UUID annee, @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                    @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au, UUID formation,
                                    Integer semestre, UUID groupe, UUID enseignant, UUID salle) {
    }

    public record PeriodeCoursDto(LocalDate debut, LocalDate fin) {
    }

    /**
     * Une séance par date. confirme : les avertissements (salle trop petite, volume dépassé) sont acceptés.
     * remplacement : motif exigé si l'enseignant n'est pas affecté à l'EC.
     */
    public record SeanceSaisieDto(@NotNull UUID anneeId, @NotNull UUID ecId, @NotEmpty @Size(max = 30) List<@NotNull UUID> groupeIds,
                                  @NotNull UUID enseignantId, @NotNull UUID salleId,
                                  @NotEmpty @Size(max = 60) List<@NotNull LocalDate> dates,
                                  @NotNull LocalTime heureDebut, @NotNull LocalTime heureFin,
                                  @Size(max = 500) String remplacement, boolean confirme) {
    }

    public record RattrapageDto(@NotNull UUID salleId, @NotNull LocalDate date, @NotNull LocalTime heureDebut,
                                @NotNull LocalTime heureFin, boolean confirme) {
    }

    /** probleme absent : la séance peut être placée ce jour-là. */
    public record OccurrenceDto(LocalDate date, String probleme) {
    }

    public record VerificationDto(List<OccurrenceDto> occurrences, List<String> avertissements) {
    }

    /** motif exigé si la séance est publiée. */
    public record RetraitDto(@Size(max = 500) String motif, boolean suivantes) {
    }

    public record FaiteDto(@NotNull Boolean faite) {
    }

    public record PublicationDto(@NotNull UUID anneeId, @NotNull UUID formationId, @NotNull @Min(1) @Max(12) Integer semestre) {
    }

    public record PublicationResultatDto(int seances) {
    }

    /** jours : 1 = lundi ... 7 = dimanche. duree : minutes d'une séance. Pause facultative. */
    public record PropositionDemandeDto(@NotNull UUID anneeId, @NotNull UUID formationId, @NotNull @Min(1) @Max(12) Integer semestre,
                                        @NotEmpty Set<@NotNull @Min(1) @Max(7) Integer> jours, @NotNull LocalTime heureDebut, @NotNull LocalTime heureFin,
                                        LocalTime pauseDebut, LocalTime pauseFin, @NotNull @Min(30) @Max(480) Integer duree) {
    }

    /** restes : ce qui n'a pas trouvé de place, avec la raison. */
    public record PropositionDto(int seances, List<CoursNonPlaceDto> restes) {
    }

    public record CoursNonPlaceDto(String ec, String groupe, String heures, String raison) {
    }

    // --- Affectations et volumes horaires ---

    public record EcPlanningDto(UUID id, String code, String intitule, String ue, String promotion, int heuresCm, int heuresTd, int heuresTp) {
    }

    public record EnseignantPlanningDto(UUID id, String nom, String matricule) {
    }

    public record SallePlanningDto(UUID id, String nom, int capacite) {
    }

    public record AffectationCoursDto(UUID id, UUID enseignantId, String enseignant, UUID ecId, UUID groupeId) {
    }

    /** derogation : motif, demandé quand la charge maximale est dépassée. */
    public record AffectationCoursSaisieDto(@NotNull UUID enseignantId, @NotNull UUID ecId,
                                            @NotEmpty @Size(max = 100) List<@NotNull UUID> groupeIds, @Size(max = 500) String derogation) {
    }

    /** Heures de service de l'année, avant et après une affectation ; maximum : absent s'il n'est pas fixé. */
    public record ChargeEnseignantDto(double avant, double apres, Integer maximum) {
    }

    /** Heures d'un EC pour un groupe : prévues par la maquette, planifiées (faites comprises), faites, et passées sans être déclarées faites. */
    public record VolumeDto(UUID ecId, UUID groupeId, double prevues, double planifiees, double faites, double aDeclarer) {
    }

    /** Ce qu'il faut pour planifier un semestre d'une formation. */
    public record SemestrePlanningDto(PeriodeCoursDto periode, List<EcPlanningDto> ecs, List<ScolariteDto.GroupeDto> groupes,
                                      List<EnseignantPlanningDto> enseignants, List<SallePlanningDto> salles,
                                      List<AffectationCoursDto> affectations, List<VolumeDto> volumes) {
    }

    // --- Contraintes ---

    public record JourFerieDto(UUID id, @NotBlank @Size(max = 100) String libelle, @NotNull LocalDate debut, @NotNull LocalDate fin) {
    }

    /** jour : 1 = lundi ... 7 = dimanche, absent pour tous les jours. Heures absentes : toute la journée. */
    public record IndisponibiliteDto(UUID id, @NotNull UUID enseignantId, String enseignant, @NotNull LocalDate debut,
                                     @NotNull LocalDate fin, @Min(1) @Max(7) Integer jour, LocalTime heureDebut,
                                     LocalTime heureFin, @Size(max = 200) String motif) {
    }
}
