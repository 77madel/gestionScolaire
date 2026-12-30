package com.gestionscolaire.repository;

import com.gestionscolaire.model.EpreuveExamen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface EpreuveExamenRepository extends JpaRepository<EpreuveExamen, UUID> {

    String TOUT = "SELECT e FROM EpreuveExamen e JOIN FETCH e.session JOIN FETCH e.matiere LEFT JOIN FETCH e.niveau LEFT JOIN FETCH e.filiere LEFT JOIN FETCH e.correcteur ";

    @Query(TOUT + "WHERE e.session.id = :session ORDER BY e.jour, e.heureDebut, e.matiere.libelle, e.id")
    List<EpreuveExamen> deLaSession(@Param("session") UUID session);

    @Query(TOUT + "WHERE e.etablissementId = :ecole AND e.jour BETWEEN :debut AND :fin")
    List<EpreuveExamen> entre(@Param("ecole") UUID ecole, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    @Query(TOUT + "WHERE e.correcteur.id = :enseignant AND e.session.anonymatLeveLe IS NULL ORDER BY e.jour, e.heureDebut, e.id")
    List<EpreuveExamen> aCorriger(@Param("enseignant") UUID enseignant);
}
