package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.MotifSortie;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record SortieEleveDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotNull MotifSortie motif,
        @NotNull LocalDate dateSortie,
        String documentJustificatif,
        String nomFichierOriginal,
        UUID validePar
) {}
