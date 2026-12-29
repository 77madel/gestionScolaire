package com.gestionscolaire.regles;

import com.gestionscolaire.model.AffectationEnseignant;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Heures par semaine d'un enseignant : un cours donné à plusieurs classes réunies ne compte qu'une fois. */
public final class ChargeHoraire {

    private ChargeHoraire() {
    }

    public static BigDecimal total(Collection<AffectationEnseignant> affectations) {
        Map<String, BigDecimal> parCours = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (AffectationEnseignant a : affectations) {
            if (a.getCodeRegroupement() == null) {
                total = total.add(a.getVolumeHoraire());
            } else {
                parCours.merge(a.getCodeRegroupement() + "/" + a.getMatiere().getId(), a.getVolumeHoraire(), BigDecimal::max);
            }
        }
        return parCours.values().stream().reduce(total, BigDecimal::add);
    }
}
