package com.gestionscolaire.repository;

import com.gestionscolaire.model.SurveillanceExamen;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SurveillanceExamenRepository extends JpaRepository<SurveillanceExamen, UUID> {

    @EntityGraph(attributePaths = {"salle", "enseignant"})
    List<SurveillanceExamen> findByEpreuveSessionId(UUID session);

    @EntityGraph(attributePaths = {"epreuve", "salle", "enseignant"})
    @Query("SELECT s FROM SurveillanceExamen s WHERE s.etablissementId = :ecole AND s.epreuve.jour BETWEEN :debut AND :fin")
    List<SurveillanceExamen> entre(@Param("ecole") UUID ecole, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    @EntityGraph(attributePaths = {"epreuve.session", "epreuve.matiere", "salle"})
    @Query("SELECT s FROM SurveillanceExamen s WHERE s.enseignant.id = :enseignant AND s.epreuve.session.publieeLe IS NOT NULL AND s.epreuve.jour >= :jour ORDER BY s.epreuve.jour, s.epreuve.heureDebut")
    List<SurveillanceExamen> aVenir(@Param("enseignant") UUID enseignant, @Param("jour") LocalDate jour);
}
