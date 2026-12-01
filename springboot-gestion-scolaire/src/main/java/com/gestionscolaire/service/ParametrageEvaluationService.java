package com.gestionscolaire.service;

import com.gestionscolaire.model.ParametrageEvaluation;

import java.util.List;
import java.util.UUID;

public interface ParametrageEvaluationService {

    ParametrageEvaluation create(ParametrageEvaluation parametrage);

    ParametrageEvaluation update(UUID id, ParametrageEvaluation parametrage);

    ParametrageEvaluation findById(UUID id);

    /** Barème/coefficient configurés pour chaque type d'évaluation d'un niveau/matière - cf. NOT-02. */
    List<ParametrageEvaluation> findByNiveauEtMatiere(UUID niveauId, UUID matiereId);

    void deleteById(UUID id);
}
