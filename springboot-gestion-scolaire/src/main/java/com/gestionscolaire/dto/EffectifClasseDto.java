package com.gestionscolaire.dto;

import java.util.UUID;

/** Effectif d'une classe pour le tableau de bord de direction - cf. STA-01. */
public record EffectifClasseDto(
        UUID classeId,
        String classeNom,
        String niveauLibelle,
        long effectif,
        Integer effectifMax
) {}
