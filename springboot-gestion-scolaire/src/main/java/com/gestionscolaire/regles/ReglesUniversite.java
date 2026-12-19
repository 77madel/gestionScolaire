package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;
import org.springframework.stereotype.Component;

/** Université (LMD) : notes sur 20, pas de rang ; UE, crédits et sessions arrivent avec le module LMD (étape 8). */
@Component
public class ReglesUniversite implements ReglesCycle {

    @Override
    public Cycle cycle() {
        return Cycle.UNIVERSITE;
    }

    @Override
    public Bareme bareme() {
        return Bareme.SUR_20;
    }

    @Override
    public boolean utiliseRang() {
        return false;
    }

    @Override
    public ModeleCarte modeleCarte() {
        return ModeleCarte.ETUDIANT;
    }

    @Override
    public Libelles libelles() {
        return Libelles.UNIVERSITAIRE;
    }
}
