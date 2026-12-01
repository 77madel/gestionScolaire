package com.gestionscolaire.dto;

import java.util.UUID;

public record LigneRecapitulatifAssiduiteDto(
        UUID eleveId,
        String matricule,
        String nom,
        String prenom,
        long absencesJustifiees,
        long absencesNonJustifiees,
        long retardsJustifies,
        long retardsNonJustifies,
        double tauxAssiduite,
        boolean alerteAbsences,
        boolean alerteRetards
) {}
