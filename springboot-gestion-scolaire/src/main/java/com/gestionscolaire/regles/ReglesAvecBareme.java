package com.gestionscolaire.regles;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ExamenNational;

import java.util.Optional;

/** Règles d'un cycle, avec un autre barème choisi par l'école pour un niveau (cahier V2, § 2.3). */
record ReglesAvecBareme(ReglesCycle cycleDorigine, Bareme bareme) implements ReglesCycle {

    @Override
    public Cycle cycle() {
        return cycleDorigine.cycle();
    }

    @Override
    public boolean utiliseRang() {
        return cycleDorigine.utiliseRang();
    }

    @Override
    public ModeleCarte modeleCarte() {
        return cycleDorigine.modeleCarte();
    }

    @Override
    public Libelles libelles() {
        return cycleDorigine.libelles();
    }

    @Override
    public Optional<ExamenNational> examenFinDeCycle() {
        return cycleDorigine.examenFinDeCycle();
    }

    @Override
    public boolean entreeApresDef() {
        return cycleDorigine.entreeApresDef();
    }

    @Override
    public Poids poids(Etablissement etablissement) {
        return cycleDorigine.poids(etablissement);
    }
}
