package com.gestionscolaire.bulletins;

import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.regles.Moyennes;

import java.math.BigDecimal;
import java.util.List;

/** Résultats d'un élève sur une période. moyenne : null sans aucune note. rang : null s'il n'est pas classé. */
record ResultatEleve(Inscription inscription, List<Matiere> matieres, BigDecimal conduite, BigDecimal totalPoints, BigDecimal totalCoefficients, BigDecimal moyenne, Integer rang, boolean exAequo) {

    record Matiere(MatiereNiveau programme, Moyennes.Parties notes, BigDecimal points, Integer rang) {
    }

    List<String> sansNote() {
        return matieres.stream().filter(m -> m.notes().moyenne() == null).map(m -> m.programme().getMatiere().getLibelle()).toList();
    }

    ResultatEleve classer(Integer rang, boolean exAequo, List<Matiere> matieres) {
        return new ResultatEleve(inscription, matieres, conduite, totalPoints, totalCoefficients, moyenne, rang, exAequo);
    }
}
