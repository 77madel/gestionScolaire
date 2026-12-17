package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypePaiement;

import java.math.BigDecimal;

/** Projection d'agrégation : total des paiements reçus pour un type donné - cf. StatistiqueFinanciereDto. */
public record SommeParTypeDto(TypePaiement type, BigDecimal total) {}
