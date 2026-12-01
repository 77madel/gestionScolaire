package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public record AbsenceDto(
        UUID id,
        UUID eleveId,
        UUID creneauId,
        @NotNull LocalDate date,
        @NotNull TypeAbsence type,
        StatutJustification statutJustification,
        String motif,
        TypeMotifAbsence typeMotif,
        String documentJustificatif,
        String nomFichierJustificatif,
        UUID saisiParId,
        LocalDateTime dateSaisie,
        UUID enseignantId,
        UUID enseignantRemplacantId,
        LocalDate nouvelleDate,
        LocalTime nouvelHeureDebut,
        LocalTime nouvelHeureFin,
        UUID nouvelleSalleId
) {}
