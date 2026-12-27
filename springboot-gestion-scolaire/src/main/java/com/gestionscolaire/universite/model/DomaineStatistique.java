package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Tableaux de bord proposés, un par domaine (EF-PIL-01 à 06). */
@Getter
@RequiredArgsConstructor
public enum DomaineStatistique {
    EFFECTIFS("Effectifs"),
    ADMISSIONS("Admissions et inscriptions"),
    REUSSITE("Réussite, redoublement et abandon"),
    FINANCES("Finances"),
    HEURES("Heures d'enseignement"),
    SALLES("Occupation des salles");

    private final String libelle;
}
