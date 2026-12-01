package com.gestionscolaire.repository;

import com.gestionscolaire.model.DevoirSoumission;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DevoirSoumissionRepository extends JpaRepository<DevoirSoumission, UUID> {

    @Override
    @EntityGraph(attributePaths = {"devoir", "eleve"})
    Optional<DevoirSoumission> findById(UUID id);

    @EntityGraph(attributePaths = {"devoir", "eleve"})
    List<DevoirSoumission> findByDevoirIdOrderByDateSoumissionDesc(UUID devoirId);

    @EntityGraph(attributePaths = {"devoir", "eleve"})
    Optional<DevoirSoumission> findByDevoirIdAndEleveId(UUID devoirId, UUID eleveId);

    @EntityGraph(attributePaths = {"devoir", "eleve"})
    List<DevoirSoumission> findByEleveId(UUID eleveId);
}
