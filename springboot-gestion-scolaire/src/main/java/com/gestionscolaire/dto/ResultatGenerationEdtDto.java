package com.gestionscolaire.dto;

import java.util.List;

/** Résultat d'une génération automatique d'emploi du temps - cf. EDT-01. */
public record ResultatGenerationEdtDto(
        List<CreneauEdtDto> creneauxCrees,
        List<String> avertissements
) {}
