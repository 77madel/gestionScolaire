package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Ce qu'un étudiant peut montrer à son garant. */
@Getter
@RequiredArgsConstructor
public enum PartGarant {
    RESULTATS("ses résultats"), PAIEMENTS("ses paiements"), ABSENCES("ses absences");

    private final String libelle;
}
