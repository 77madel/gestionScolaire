package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Projection d'agrégation : total des paiements reçus pour une année scolaire - cf. StatistiqueFinanciereDto. */
public record SommeParAnneeDto(UUID anneeScolaireId, BigDecimal total) {}
