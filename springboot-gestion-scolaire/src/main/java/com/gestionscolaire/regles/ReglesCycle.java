package com.gestionscolaire.regles;

import com.gestionscolaire.model.enums.Cycle;

/**
 * Point d'entrée unique de toutes les règles propres à un cycle. Un service métier ne teste
 * jamais le cycle lui-même (aucun "if (cycle == ...)") : il demande ReglesCycleResolver.pour(classe)
 * et appelle ces méthodes. La règle ArchUnit ArchitectureTest le vérifie.
 *
 * Étape 2 : barème, rang, carte, libellés. Les étapes 4 et 5 ajouteront le calcul de moyenne,
 * les périodes et la décision de fin d'année.
 */
public interface ReglesCycle {

    Cycle cycle();

    Bareme bareme();

    /** Le bulletin de ce cycle affiche-t-il un rang de classe ? */
    boolean utiliseRang();

    ModeleCarte modeleCarte();

    Libelles libelles();
}
