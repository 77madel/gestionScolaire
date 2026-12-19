package com.gestionscolaire.model.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Profil d'un établissement, choisi à sa création : l'ensemble des cycles qu'il peut ouvrir.
 * L'université n'est jamais combinable avec les autres cycles.
 */
public enum ProfilEtablissement {
    FONDAMENTAL(EnumSet.of(Cycle.FONDAMENTAL_1, Cycle.FONDAMENTAL_2)),
    SECONDAIRE(EnumSet.of(Cycle.SECONDAIRE)),
    /** Groupe scolaire : fondamental et lycée dans le même établissement. */
    FONDAMENTAL_SECONDAIRE(EnumSet.of(Cycle.FONDAMENTAL_1, Cycle.FONDAMENTAL_2, Cycle.SECONDAIRE)),
    UNIVERSITE(EnumSet.of(Cycle.UNIVERSITE));

    private final Set<Cycle> cyclesAutorises;

    ProfilEtablissement(Set<Cycle> cyclesAutorises) {
        this.cyclesAutorises = Collections.unmodifiableSet(cyclesAutorises);
    }

    public Set<Cycle> cyclesAutorises() {
        return cyclesAutorises;
    }

    public boolean autorise(Cycle cycle) {
        return cycle != null && cyclesAutorises.contains(cycle);
    }
}
