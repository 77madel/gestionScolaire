package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;
import org.springframework.stereotype.Component;

/** Fondamental, second cycle (7e à 9e année) : notes sur 20, coefficients, rang. */
@Component
public class ReglesFondamental2 implements ReglesCycle {

    @Override
    public Cycle cycle() {
        return Cycle.FONDAMENTAL_2;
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
        return ModeleCarte.SCOLAIRE_FONDAMENTAL;
    }

    @Override
    public Libelles libelles() {
        return Libelles.SCOLAIRE;
    }

    @Override
    public java.util.Optional<com.gestionscolaire.model.enums.ExamenNational> examenFinDeCycle() {
        return java.util.Optional.of(com.gestionscolaire.model.enums.ExamenNational.DEF);
    }
}
