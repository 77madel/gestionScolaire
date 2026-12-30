package com.gestionscolaire.repository;

import com.gestionscolaire.model.Lecon;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeconRepository extends JpaRepository<Lecon, UUID> {

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant"})
    List<Lecon> findByClasseIdAndEtablissementIdAndDateLeconBetweenOrderByDateLeconDesc(UUID classeId, UUID etablissementId, LocalDate du, LocalDate au);

    @EntityGraph(attributePaths = {"classe", "matiere"})
    List<Lecon> findByEnseignantIdAndDateLeconBetweenOrderByDateLeconDesc(UUID enseignantId, LocalDate du, LocalDate au);

    Optional<Lecon> findByClasseIdAndMatiereIdAndEnseignantIdAndDateLecon(UUID classeId, UUID matiereId, UUID enseignantId, LocalDate date);

    /** (classe, matière, nombre de leçons, dernière date) sur ces dates */
    @Query("SELECT l.classe.id, l.matiere.id, COUNT(l), MAX(l.dateLecon) FROM Lecon l WHERE l.etablissementId = :etablissementId AND l.dateLecon BETWEEN :du AND :au GROUP BY l.classe.id, l.matiere.id")
    List<Object[]> compter(@Param("etablissementId") UUID etablissementId, @Param("du") LocalDate du, @Param("au") LocalDate au);

    /** Le dernier avancement noté pour chaque classe et matière. */
    @Query("SELECT l FROM Lecon l WHERE l.etablissementId = :etablissementId AND l.avancement IS NOT NULL AND l.dateLecon BETWEEN :du AND :au AND NOT EXISTS (SELECT s FROM Lecon s WHERE s.classe = l.classe "
            + "AND s.matiere = l.matiere AND s.avancement IS NOT NULL AND s.dateLecon BETWEEN :du AND :au AND s.dateLecon > l.dateLecon)")
    List<Lecon> avancements(@Param("etablissementId") UUID etablissementId, @Param("du") LocalDate du, @Param("au") LocalDate au);
}
