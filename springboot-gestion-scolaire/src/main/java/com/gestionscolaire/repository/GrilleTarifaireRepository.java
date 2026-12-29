package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface GrilleTarifaireRepository extends JpaRepository<GrilleTarifaire, UUID> {

    /** Avec leur portée : open-in-view est désactivé. */
    @Query("SELECT g FROM GrilleTarifaire g JOIN FETCH g.niveau LEFT JOIN FETCH g.filiere LEFT JOIN FETCH g.classe "
            + "WHERE g.anneeScolaire.id = :anneeScolaireId AND g.etablissementId = :etablissementId")
    List<GrilleTarifaire> findByAnneeScolaireIdAndEtablissementId(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);
}
