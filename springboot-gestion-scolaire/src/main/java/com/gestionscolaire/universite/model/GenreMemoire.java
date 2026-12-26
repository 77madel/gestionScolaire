package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Travail de fin de parcours. */
@Getter
@RequiredArgsConstructor
public enum GenreMemoire {
    MEMOIRE("Mémoire"),
    PROJET("Projet"),
    RAPPORT_STAGE("Rapport de stage");

    private final String libelle;
}
