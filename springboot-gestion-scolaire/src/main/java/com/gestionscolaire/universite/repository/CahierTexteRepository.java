package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CahierTexte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface CahierTexteRepository extends JpaRepository<CahierTexte, UUID> {

    List<CahierTexte> findByAnneeIdAndEcCodeOrderByJourDescCreeLeDesc(UUID anneeId, String ecCode);

    boolean existsByGroupeId(UUID groupeId);

    boolean existsBySeanceId(UUID seanceId);

    @Query("SELECT DISTINCT c.seanceId FROM CahierTexte c WHERE c.seanceId IN :seanceIds")
    Set<UUID> seancesRemplies(Collection<UUID> seanceIds);
}
