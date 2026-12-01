package com.gestionscolaire.dto;

import java.util.UUID;

/** Effectif agrégé d'un niveau (somme de ses classes) pour le tableau de bord - cf. STA-01. */
public record EffectifNiveauDto(
        UUID niveauId,
        String niveauLibelle,
        long effectif
) {}
