package com.gestionscolaire.model.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Profil d'un établissement, choisi à sa création : l'ensemble des cycles qu'il peut ouvrir.
 * L'université n'est jamais combinable avec les autres cycles.
 */
public enum ProfilEtablissement {
    FONDAMENTAL(EnumSet.of(Cycle.FONDAMENTAL_1, Cycle.FONDAMENTAL_2),
            EnumSet.of(Module.NOTES_TRIMESTRIELLES, Module.COMPETENCES, Module.EXAMEN_DEF)),
    SECONDAIRE(EnumSet.of(Cycle.SECONDAIRE),
            EnumSet.of(Module.NOTES_TRIMESTRIELLES, Module.EXAMEN_BAC)),
    /** Groupe scolaire : fondamental et lycée dans le même établissement. */
    FONDAMENTAL_SECONDAIRE(EnumSet.of(Cycle.FONDAMENTAL_1, Cycle.FONDAMENTAL_2, Cycle.SECONDAIRE),
            EnumSet.of(Module.NOTES_TRIMESTRIELLES, Module.COMPETENCES, Module.EXAMEN_DEF, Module.EXAMEN_BAC)),
    UNIVERSITE(EnumSet.of(Cycle.UNIVERSITE),
            EnumSet.of(Module.LMD));

    private final Set<Cycle> cyclesAutorises;
    private final Set<Module> modulesActifs;

    ProfilEtablissement(Set<Cycle> cyclesAutorises, Set<Module> modulesActifs) {
        this.cyclesAutorises = Collections.unmodifiableSet(cyclesAutorises);
        this.modulesActifs = Collections.unmodifiableSet(modulesActifs);
    }

    /** Modules fonctionnels ouverts par ce profil. */
    public Set<Module> modulesActifs() {
        return modulesActifs;
    }

    public boolean moduleActif(Module module) {
        return module != null && modulesActifs.contains(module);
    }

    public Set<Cycle> cyclesAutorises() {
        return cyclesAutorises;
    }

    public boolean autorise(Cycle cycle) {
        return cycle != null && cyclesAutorises.contains(cycle);
    }
}
