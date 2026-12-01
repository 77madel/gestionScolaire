package com.gestionscolaire.service;

import java.util.UUID;

/**
 * Une ligne de l'état récapitulatif d'assiduité d'un élève sur une période (absences/retards
 * justifiés et non justifiés, taux d'assiduité, dépassement des seuils d'alerte) - cf. ABS-07.
 */
public record LigneRecapitulatifAssiduite(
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
