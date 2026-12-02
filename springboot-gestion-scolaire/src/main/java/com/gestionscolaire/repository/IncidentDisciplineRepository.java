package com.gestionscolaire.repository;

import com.gestionscolaire.model.IncidentDiscipline;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IncidentDisciplineRepository extends JpaRepository<IncidentDiscipline, UUID> {

    @Override
    @EntityGraph(attributePaths = {"eleve", "periode", "saisiPar"})
    Optional<IncidentDiscipline> findById(UUID id);

    List<IncidentDiscipline> findByEleveIdOrderByDateDesc(UUID eleveId);

    List<IncidentDiscipline> findByEleveIdAndEtablissementIdOrderByDateDesc(UUID eleveId, UUID etablissementId);

    long countByEleveIdAndPeriodeId(UUID eleveId, UUID periodeId);
}
