package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;

import java.time.LocalDate;
import java.util.UUID;

public record DecisionFinAnneeDto(
        UUID id,
        UUID eleveId,
        UUID anneeScolaireId,
        TypeDecision typeDecision,
        UUID niveauProposeId,
        UUID niveauValideId,
        LocalDate dateProposition,
        LocalDate dateValidation,
        UUID validateParId,
        StatutDecision statut,
        com.gestionscolaire.model.enums.MotifSortie motifSortie,
        java.math.BigDecimal moyenneAnnuelle,
        boolean aExaminer,
        boolean alerteRedoublements
) {}
