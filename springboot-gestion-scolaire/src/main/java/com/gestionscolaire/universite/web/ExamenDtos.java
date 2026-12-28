package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.web.EvaluationDtos.DatesDto;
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

/** Organisation des examens : heures, salles, surveillants et places (EF-EVA-02 à 04). */
public final class ExamenDtos {

    private ExamenDtos() {
    }

    /** places : celles qu'on utilise. occupees : étudiants placés. */
    public record SalleExamenDto(UUID salleId, String nom, int places, int occupees, List<UUID> surveillants) {
    }

    /** levee : les noms sont revenus à côté des notes. publieLe absent : les étudiants ne voient encore ni l'heure ni la salle. */
    public record OrganisationDto(LocalDateTime debut, LocalDateTime fin, boolean anonyme, boolean levee, LocalDateTime publieLe, List<SalleExamenDto> salles) {
    }

    /** etudiants absent : la liste de rattrapage n'est pas encore connue. manques : ce qui empêche d'envoyer les convocations. */
    public record ExamenDto(UUID evaluationId, UUID ecId, String code, String cours, String intitule, TypeEvaluation type, LocalDate date,
                            Integer etudiants, OrganisationDto organisation, boolean modifiable, boolean notes, List<String> manques) {
    }

    public record SalleChoixDto(UUID id, String nom, int capacite) {
    }

    public record SurveillantChoixDto(UUID id, String nom) {
    }

    /** sansExamen : EC du semestre qui en attendent un, et pour lesquels l'enseignant ne l'a pas encore créé. */
    public record ExamensDto(DatesDto session, DatesDto rattrapage, List<ExamenDto> examens, List<String> sansExamen,
                             List<SalleChoixDto> salles, List<SurveillantChoixDto> surveillants) {
    }

    public record SalleSaisieDto(@NotNull UUID salleId, @NotNull @Min(1) @Max(5000) Integer places, @NotNull @Size(max = 20) List<@NotNull UUID> surveillants) {
    }

    public record OrganisationSaisieDto(@NotNull LocalDateTime debut, @NotNull LocalDateTime fin, @NotNull Boolean anonyme,
                                        @NotEmpty @Size(max = 50) List<@NotNull @Valid SalleSaisieDto> salles) {
    }

    public record SurveillanceDto(UUID evaluationId, UUID salleId, String cours, String intitule, LocalDateTime debut, LocalDateTime fin, String salle,
                                  int etudiants, List<String> collegues) {
    }
}
