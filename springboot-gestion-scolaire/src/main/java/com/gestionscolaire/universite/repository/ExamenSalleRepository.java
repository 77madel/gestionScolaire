package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ExamenSalle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExamenSalleRepository extends JpaRepository<ExamenSalle, UUID> {

    List<ExamenSalle> findByEvaluationIdIn(Collection<UUID> evaluationIds);
}
