package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.JourSemaine;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.UUID;

public record CreneauEdtDto(
        UUID id,
        @NotNull UUID classeId,
        @NotNull UUID matiereId,
        @NotNull UUID enseignantId,
        @NotNull UUID salleId,
        @NotNull UUID anneeScolaireId,
        @NotNull JourSemaine jourSemaine,
        @NotNull LocalTime heureDebut,
        @NotNull LocalTime heureFin
) {}
