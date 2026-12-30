package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;
import org.springframework.stereotype.Component;

/** Secondaire (10e, 11e, Terminale) : notes sur 20, coefficients, rang, moyenne annuelle. */
@Component
public class ReglesSecondaire implements ReglesCycle {

    @Override
    public Cycle cycle() {
        return Cycle.SECONDAIRE;
    }

    @Override
    public Bareme bareme() {
        return Bareme.SUR_20;
    }

    @Override
    public boolean utiliseRang() {
        return true;
    }

    @Override
    public ModeleCarte modeleCarte() {
        return ModeleCarte.LYCEEN;
    }

    @Override
    public boolean entreeApresDef() {
        return true;
    }

    @Override
    public Libelles libelles() {
        return Libelles.LYCEE;
    }

    @Override
    public java.util.Optional<com.gestionscolaire.model.enums.ExamenNational> examenFinDeCycle() {
        return java.util.Optional.of(com.gestionscolaire.model.enums.ExamenNational.BAC);
    }
}
