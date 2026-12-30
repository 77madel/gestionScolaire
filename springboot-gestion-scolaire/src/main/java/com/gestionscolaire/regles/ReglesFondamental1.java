package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;
import org.springframework.stereotype.Component;

/** Fondamental, premier cycle (1re à 6e année) : notes sur 10 (ou compétences), rang optionnel désactivé par défaut. */
@Component
public class ReglesFondamental1 implements ReglesCycle {

    @Override
    public Cycle cycle() {
        return Cycle.FONDAMENTAL_1;
    }

    @Override
    public Bareme bareme() {
        return Bareme.SUR_10;
    }

    @Override
    public boolean utiliseRang() {
        return false;
    }

    @Override
    public ModeleCarte modeleCarte() {
        return ModeleCarte.SCOLAIRE_FONDAMENTAL;
    }

    @Override
    public Libelles libelles() {
        return Libelles.SCOLAIRE;
    }

    /** Moyenne des compositions mensuelles, sauf réglage de l'établissement. */
    @Override
    public Poids poids(com.gestionscolaire.model.Etablissement etablissement) {
        return etablissement == null ? new Poids(java.math.BigDecimal.ZERO, java.math.BigDecimal.ONE)
                : new Poids(etablissement.getBulletinCoefClasseCycle1(), etablissement.getBulletinCoefCompositionCycle1());
    }
}
