package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.*;
import java.util.*;

public interface JourNonTravailleRepository extends JpaRepository<JourNonTravaille, UUID> {

    @Query("SELECT j FROM JourNonTravaille j WHERE j.etablissementId = :etablissementId AND j.fin >= :debut AND j.debut <= :fin ORDER BY j.debut")
    List<JourNonTravaille> entre(@Param("etablissementId") UUID etablissementId, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    List<JourNonTravaille> findByAnneeScolaireIdAndEtablissementIdOrderByDebut(UUID anneeScolaireId, UUID etablissementId);
}
