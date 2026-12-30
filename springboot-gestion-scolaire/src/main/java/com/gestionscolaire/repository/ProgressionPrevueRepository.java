package com.gestionscolaire.repository;

import com.gestionscolaire.model.ProgressionPrevue;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProgressionPrevueRepository extends JpaRepository<ProgressionPrevue, UUID> {

    @EntityGraph(attributePaths = "periode")
    List<ProgressionPrevue> findByEtablissementIdAndPeriodeAnneeScolaireId(UUID etablissementId, UUID anneeScolaireId);
}
