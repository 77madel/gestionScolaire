package com.gestionscolaire.model.enums;

import lombok.Getter;

/** Données qui peuvent s'effacer après une durée (DCP-06). Bulletins, notes, paiements et journal se gardent toujours. */
@Getter
public enum TypeDonneeConservee {

    /** Six mois tant que l'école n'a rien choisi : ce sont des demandes sans suite. */
    PREINSCRIPTIONS(6, true),
    JUSTIFICATIFS(12, false),
    MESSAGES(24, false),
    ANCIENS_ELEVES(12, false),
    POINTAGES(12, false);

    private final int moisProposes;
    /** Sans choix de l'école, la durée proposée s'applique ; sinon rien ne s'efface. */
    private final boolean parDefaut;

    TypeDonneeConservee(int moisProposes, boolean parDefaut) {
        this.moisProposes = moisProposes;
        this.parDefaut = parDefaut;
    }
}
