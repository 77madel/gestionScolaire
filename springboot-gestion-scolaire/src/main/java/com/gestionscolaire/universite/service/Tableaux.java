package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.FormatStatistique;
import com.gestionscolaire.universite.web.StatistiqueDtos.ColonneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;

import java.util.Arrays;
import java.util.List;

/** Aides pour composer les tableaux statistiques. */
final class Tableaux {

    private Tableaux() {
    }

    static ColonneDto texte(String titre) {
        return new ColonneDto(titre, FormatStatistique.TEXTE);
    }

    static ColonneDto nombre(String titre) {
        return new ColonneDto(titre, FormatStatistique.NOMBRE);
    }

    static ColonneDto ecart(String titre) {
        return new ColonneDto(titre, FormatStatistique.ECART);
    }

    static ColonneDto taux(String titre) {
        return new ColonneDto(titre, FormatStatistique.TAUX);
    }

    static ColonneDto heures(String titre) {
        return new ColonneDto(titre, FormatStatistique.HEURES);
    }

    static ColonneDto montant(String titre) {
        return new ColonneDto(titre, FormatStatistique.MONTANT);
    }

    /** Accepte des valeurs absentes. */
    static List<Object> valeurs(Object... valeurs) {
        return Arrays.asList(valeurs);
    }

    static LigneDto ligne(Object... valeurs) {
        return new LigneDto(valeurs(valeurs), null);
    }

    /** Pourcentage à une décimale, null quand il n'y a rien à compter. */
    static Double part(long partie, long tout) {
        return tout == 0 ? null : Math.round(1000d * partie / tout) / 10d;
    }

    static Long difference(long valeur, Long precedent) {
        return precedent == null ? null : valeur - precedent;
    }
}
