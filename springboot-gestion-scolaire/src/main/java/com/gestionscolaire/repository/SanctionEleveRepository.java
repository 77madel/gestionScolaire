package com.gestionscolaire.repository;

import com.gestionscolaire.model.SanctionEleve;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SanctionEleveRepository extends JpaRepository<SanctionEleve, UUID> {

    @EntityGraph(attributePaths = {"incident.eleve", "decideePar"})
    List<SanctionEleve> findByIncidentIdIn(Collection<UUID> incidents);

    @Override
    @EntityGraph(attributePaths = {"incident.eleve", "proposeePar"})
    Optional<SanctionEleve> findById(UUID id);

    long countByEtablissementIdAndDecideeLeIsNull(java.util.UUID etablissementId);
}
