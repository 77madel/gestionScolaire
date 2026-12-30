package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface EcheanceScolariteRepository extends JpaRepository<EcheanceScolarite, UUID> {

    @Query("SELECT e FROM EcheanceScolarite e JOIN FETCH e.niveau LEFT JOIN FETCH e.filiere LEFT JOIN FETCH e.classe "
            + "WHERE e.anneeScolaire.id = :anneeScolaireId AND e.etablissementId = :etablissementId ORDER BY e.dateEcheance")
    List<EcheanceScolarite> findByAnneeScolaireIdAndEtablissementId(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);
}
