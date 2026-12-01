package com.gestionscolaire.repository;

import com.gestionscolaire.model.ParametrageEvaluation;
import com.gestionscolaire.model.enums.TypeEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ParametrageEvaluationRepository extends JpaRepository<ParametrageEvaluation, UUID> {

    /** Barème/coefficient configurés pour chaque type d'évaluation d'un niveau/matière - cf. NOT-02. */
    List<ParametrageEvaluation> findByNiveauIdAndMatiereId(UUID niveauId, UUID matiereId);

    Optional<ParametrageEvaluation> findByNiveauIdAndMatiereIdAndTypeEvaluation(
            UUID niveauId, UUID matiereId, TypeEvaluation typeEvaluation);
}
