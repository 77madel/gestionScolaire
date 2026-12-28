package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.web.PlanningDtos.EnseignantPlanningDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DoubleCorrectionDtos {

    private DoubleCorrectionDtos() {
    }

    /** correcteurId : absent pour arrêter la double correction. */
    public record SecondCorrecteurDto(UUID correcteurId) {
    }

    /** enseignants : à qui la confier ; vide pour qui ne peut pas la décider. ecartMax : sur 20. */
    public record DoubleCorrectionDto(UUID evaluationId, UUID anneeId, UUID ecId, String cours, String epreuve, LocalDate date, BigDecimal bareme, boolean anonyme,
                                      UUID correcteurId, String correcteur, List<EnseignantPlanningDto> enseignants, BigDecimal ecartMax,
                                      boolean modifiable, List<CopieDoubleDto> copies) {
    }

    /** premiere et seconde n'apparaissent que si les deux existent. finale : la note retenue, si elle vaut encore. */
    public record CopieDoubleDto(UUID reference, String nom, EtatNote etat, BigDecimal premiere, BigDecimal seconde, BigDecimal ecart, boolean ecartFort,
                                 BigDecimal moyenne, BigDecimal finale, String manque) {
    }

    public record HarmonisationDto(@NotEmpty List<@NotNull @Valid NoteCopieDto> notes) {
    }

    /** valeur : absente pour vider la case du second correcteur. */
    public record NoteCopieDto(@NotNull UUID reference, BigDecimal valeur) {
    }

    public record SecondeEpreuveDto(UUID evaluationId, String cours, String epreuve, String annee, LocalDate date, BigDecimal bareme, int remplies, int copies) {
    }

    /** Feuille du second correcteur : la première note n'y est jamais. raison : pourquoi il ne peut pas écrire. */
    public record SecondeFeuilleDto(SecondeEpreuveDto epreuve, String raison, List<CopieSecondeDto> copies) {
    }

    public record CopieSecondeDto(UUID reference, String nom, BigDecimal valeur, boolean harmonisee) {
    }
}
