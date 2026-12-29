package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.*;
import java.util.*;

public interface AppelClasseRepository extends JpaRepository<AppelClasse, UUID> {

    @EntityGraph(attributePaths = "faitPar")
    List<AppelClasse> findByEtablissementIdAndDateBetween(UUID etablissementId, LocalDate debut, LocalDate fin);

    boolean existsByEtablissementIdAndStatutAndDateGreaterThanEqual(UUID etablissementId, StatutAppelClasse statut, LocalDate depuis);

    @EntityGraph(attributePaths = "creneau")
    @Query("SELECT a FROM AppelClasse a WHERE a.etablissementId = :etablissementId AND a.creneau IS NOT NULL AND a.date >= :date")
    List<AppelClasse> findSurCoursDepuis(@Param("etablissementId") UUID etablissementId, @Param("date") LocalDate date);
}
