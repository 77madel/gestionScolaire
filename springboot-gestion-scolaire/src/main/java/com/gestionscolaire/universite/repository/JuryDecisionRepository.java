package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.JuryDecision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JuryDecisionRepository extends JpaRepository<JuryDecision, UUID> {

    List<JuryDecision> findByJuryId(UUID juryId);

    List<JuryDecision> findByJuryIdIn(Collection<UUID> juryIds);
}
