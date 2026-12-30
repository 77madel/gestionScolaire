package com.gestionscolaire.repository;

import com.gestionscolaire.model.BilletEleve;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BilletEleveRepository extends JpaRepository<BilletEleve, UUID> {

    @EntityGraph(attributePaths = {"eleve", "emisPar"})
    List<BilletEleve> findByEtablissementIdAndDateHeureBetweenOrderByDateHeureDesc(UUID etablissementId, LocalDateTime du, LocalDateTime au);

    @EntityGraph(attributePaths = {"eleve", "emisPar"})
    List<BilletEleve> findFirst20ByEleveIdOrderByDateHeureDesc(UUID eleveId);

    @Override
    @EntityGraph(attributePaths = {"eleve", "emisPar"})
    Optional<BilletEleve> findById(UUID id);
}
