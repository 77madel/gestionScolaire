package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageEvaluationRepository extends JpaRepository<ReglageEvaluation, UUID> {
}
