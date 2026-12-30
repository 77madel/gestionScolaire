package com.gestionscolaire.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.gestionscolaire.model.HeureEffectuee;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface HeureEffectueeRepository extends JpaRepository<HeureEffectuee, UUID> {

    @EntityGraph(attributePaths = "enseignant")
    List<HeureEffectuee> findByEtablissementIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(UUID etablissementId, LocalDate du, LocalDate au);

    List<HeureEffectuee> findByEnseignantIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(UUID enseignantId, LocalDate du, LocalDate au);

    @Query("SELECT COUNT(DISTINCT h.enseignant.id) FROM HeureEffectuee h WHERE h.etablissementId = :ecole AND h.dateCours BETWEEN :du AND :au "
            + "AND h.statut IN (com.gestionscolaire.model.enums.StatutHeure.A_VALIDER, com.gestionscolaire.model.enums.StatutHeure.CONTESTEE)")
    long enseignantsAValider(@Param("ecole") UUID ecole, @Param("du") LocalDate du, @Param("au") LocalDate au);
}
