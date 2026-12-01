package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record IncidentDisciplineDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotNull UUID periodeId,
        @NotNull LocalDate date,
        @NotNull String motif,
        UUID saisiParId,
        LocalDateTime dateSaisie
) {}
