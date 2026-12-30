package com.gestionscolaire.repository;

import com.gestionscolaire.model.IncidentDiscipline;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    /** (élève, nombre d'incidents entre ces dates) */
    @Query("SELECT i.eleve.id, COUNT(i) FROM IncidentDiscipline i WHERE i.eleve.id IN :eleves AND i.date BETWEEN :debut AND :fin GROUP BY i.eleve.id")
    List<Object[]> compter(@Param("eleves") java.util.Collection<UUID> eleves, @Param("debut") java.time.LocalDate debut, @Param("fin") java.time.LocalDate fin);
}
