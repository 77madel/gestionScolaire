package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeAbsence;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Une ligne de l'appel : un élève marqué absent ou en retard - cf. ABS-01. */
public record AppelEntreeDto(
        @NotNull UUID eleveId,
        @NotNull TypeAbsence type,
        String motif
) {}
