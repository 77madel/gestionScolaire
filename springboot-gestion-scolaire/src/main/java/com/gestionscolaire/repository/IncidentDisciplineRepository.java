package com.gestionscolaire.repository;

import com.gestionscolaire.model.IncidentDiscipline;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentDisciplineRepository extends JpaRepository<IncidentDiscipline, UUID> {

    @Override
    @EntityGraph(attributePaths = {"eleve", "saisiPar"})
    Optional<IncidentDiscipline> findById(UUID id);

    @EntityGraph(attributePaths = {"eleve", "saisiPar"})
    List<IncidentDiscipline> findByEleveIdAndEtablissementIdOrderByDateDesc(UUID eleveId, UUID etablissementId);

    @EntityGraph(attributePaths = {"eleve", "saisiPar"})
    List<IncidentDiscipline> findByEtablissementIdAndDateBetweenOrderByDateDescDateSaisieDesc(UUID etablissementId, LocalDate du, LocalDate au);

    /** Ceux qui comptent dans la conduite : (élève, nombre d'incidents traités entre ces dates) */
    @Query("SELECT i.eleve.id, COUNT(i) FROM IncidentDiscipline i WHERE i.eleve.id IN :eleves AND i.date BETWEEN :debut AND :fin AND i.type = com.gestionscolaire.model.enums.TypeFait.INCIDENT "
            + "AND i.statut = com.gestionscolaire.model.enums.StatutFait.TRAITE GROUP BY i.eleve.id")
    List<Object[]> compter(@Param("eleves") Collection<UUID> eleves, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    long countByEtablissementIdAndTypeAndStatut(UUID etablissementId, com.gestionscolaire.model.enums.TypeFait type, com.gestionscolaire.model.enums.StatutFait statut);

    long countByEtablissementIdAndTypeAndDateBetween(UUID etablissementId, com.gestionscolaire.model.enums.TypeFait type, LocalDate du, LocalDate au);
}
