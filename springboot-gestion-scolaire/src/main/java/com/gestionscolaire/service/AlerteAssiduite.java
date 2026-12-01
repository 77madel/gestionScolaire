package com.gestionscolaire.service;

/**
 * Résultat de l'évaluation des seuils d'alerte d'assiduité d'un élève sur une période
 * (absences/retards non justifiés comparés aux seuils paramétrés par l'établissement) - cf. ABS-05.
 */
public record AlerteAssiduite(
        long absencesNonJustifiees,
        long retardsNonJustifies,
        int seuilAbsencesNonJustifiees,
        int seuilRetardsNonJustifies,
        boolean alerteAbsences,
        boolean alerteRetards
) {}
