package com.gestionscolaire.dto;

/** Paramétrage des périodes propre à l'établissement (GET/PUT /api/periodes/parametrage). */
public record ParametragePeriodesDto(boolean chevauchementAutorise) {}
