package com.gestionscolaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Création d'un nouvel établissement accompagnée de son premier compte administrateur. */
public record EtablissementCreationDto(
        @Valid @NotNull EtablissementDto etablissement,
        @Valid @NotNull PremierAdminDto premierAdmin
) {}
