package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.OrganisationExamen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface OrganisationExamenRepository extends JpaRepository<OrganisationExamen, UUID> {

    List<OrganisationExamen> findByEtablissementIdAndPublieLeIsNotNull(UUID etablissementId);

    /** Examens de l'établissement qui ont lieu pendant ce créneau. */
    @Query("SELECT x FROM OrganisationExamen x WHERE x.etablissementId = :etablissementId AND x.debut < :fin AND x.fin > :debut ORDER BY x.debut")
    List<OrganisationExamen> chevauchant(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);
}
