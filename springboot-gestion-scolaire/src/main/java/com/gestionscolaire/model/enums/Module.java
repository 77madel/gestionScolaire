package com.gestionscolaire.model.enums;

/**
 * Modules fonctionnels activables selon le profil de l'établissement. Un écran ou une route
 * d'API propre à un module le déclare (@ModuleRequis côté serveur, moduleGuard/siModule côté
 * Angular) : inactif, il est invisible dans l'interface et répond 404 côté API.
 */
public enum Module {
    /** Notes chiffrées par périodes (trimestres), coefficients, rang. */
    NOTES_TRIMESTRIELLES,
    /** Évaluation par compétences (acquis / en cours / non acquis), fondamental 1er cycle. */
    COMPETENCES,
    /** Diplôme d'études fondamentales (fin de 9e année). */
    EXAMEN_DEF,
    /** Baccalauréat (fin de Terminale). */
    EXAMEN_BAC,
    /** Système LMD : semestres, UE, crédits, sessions (module université, étape 8). */
    LMD
}
