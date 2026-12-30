package com.gestionscolaire.repository;

import com.gestionscolaire.model.SessionExamen;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SessionExamenRepository extends JpaRepository<SessionExamen, UUID> {

    @EntityGraph(attributePaths = {"anneeScolaire"})
    List<SessionExamen> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);
}
