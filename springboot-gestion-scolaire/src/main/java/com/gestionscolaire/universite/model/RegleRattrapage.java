package com.gestionscolaire.universite.model;

/** Note retenue pour un ECUE repassé au rattrapage (réglage de l'établissement). */
public enum RegleRattrapage {
    /** La meilleure des deux notes (normale, rattrapage). */
    MEILLEURE_NOTE,
    /** La note du rattrapage remplace celle de la session normale. */
    NOTE_RATTRAPAGE
}
