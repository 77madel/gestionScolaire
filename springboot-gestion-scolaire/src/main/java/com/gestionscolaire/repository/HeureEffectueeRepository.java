package com.gestionscolaire.repository;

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
}
