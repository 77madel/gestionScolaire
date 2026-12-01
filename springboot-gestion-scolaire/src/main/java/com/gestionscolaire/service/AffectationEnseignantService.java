package com.gestionscolaire.service;

import com.gestionscolaire.model.AffectationEnseignant;

import java.util.List;
import java.util.UUID;

public interface AffectationEnseignantService {

    /**
     * Affecte un enseignant à une classe/matière ; si l'enseignant a une charge horaire
     * hebdomadaire maximale contractuelle renseignée, vérifie automatiquement qu'elle n'est
     * pas dépassée - cf. CLS-06.
     */
    AffectationEnseignant affecter(AffectationEnseignant affectation);

    AffectationEnseignant findById(UUID id);

    List<AffectationEnseignant> findByEnseignant(UUID enseignantId, UUID anneeScolaireId);

    List<AffectationEnseignant> findByClasse(UUID classeId, UUID anneeScolaireId);

    void deleteById(UUID id);
}
