package com.gestionscolaire.dto;

public record AlerteAssiduiteDto(
        long absencesNonJustifiees,
        long retardsNonJustifies,
        int seuilAbsencesNonJustifiees,
        int seuilRetardsNonJustifies,
        boolean alerteAbsences,
        boolean alerteRetards
) {}
