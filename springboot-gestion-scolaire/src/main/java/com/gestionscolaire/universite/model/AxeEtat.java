package com.gestionscolaire.universite.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Ce qui range les étudiants dans un état statistique. */
@Getter
@RequiredArgsConstructor
public enum AxeEtat {
    FACULTE("Faculté", false),
    DEPARTEMENT("Département", false),
    DOMAINE("Domaine", false),
    FORMATION("Formation", false),
    DIPLOME("Diplôme préparé", true),
    ANNEE_ETUDES("Année d'études", true),
    SEXE("Sexe", true),
    AGE("Âge", true),
    NATIONALITE("Nationalité", false),
    TYPE_INSCRIPTION("Type d'inscription", true),
    STATUT_FRAIS("Statut pour les frais", false),
    SITUATION("Situation", true);

    private final String libelle;
    /** Assez peu de valeurs pour tenir en colonnes sur une page. */
    private final boolean enColonnes;
}
