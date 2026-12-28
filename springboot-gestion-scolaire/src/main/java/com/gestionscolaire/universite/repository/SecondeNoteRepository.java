package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SecondeNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SecondeNoteRepository extends JpaRepository<SecondeNote, UUID> {

    List<SecondeNote> findByEvaluationId(UUID evaluationId);

    boolean existsByEvaluationId(UUID evaluationId);
}
