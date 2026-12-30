package com.gestionscolaire.repository;

import com.gestionscolaire.model.SuiviAncien;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SuiviAncienRepository extends JpaRepository<SuiviAncien, UUID> {

    Optional<SuiviAncien> findByEleveId(UUID eleveId);

    @EntityGraph(attributePaths = {"eleve"})
    List<SuiviAncien> findByEtablissementId(UUID etablissementId);
}
