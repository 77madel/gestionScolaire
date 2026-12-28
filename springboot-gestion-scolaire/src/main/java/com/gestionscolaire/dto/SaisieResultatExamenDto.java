package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ResultatExamen;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SaisieResultatExamenDto(@NotNull UUID eleveId, @NotNull UUID anneeScolaireId, @NotNull ResultatExamen resultat) {
}
