package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ExamenSurveillant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExamenSurveillantRepository extends JpaRepository<ExamenSurveillant, UUID> {

    List<ExamenSurveillant> findByEvaluationIdIn(Collection<UUID> evaluationIds);

    List<ExamenSurveillant> findByEnseignantId(UUID enseignantId);
}
