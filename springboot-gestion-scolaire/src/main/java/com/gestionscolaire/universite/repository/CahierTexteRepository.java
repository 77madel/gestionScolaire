package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CahierTexte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CahierTexteRepository extends JpaRepository<CahierTexte, UUID> {

    List<CahierTexte> findByAnneeIdAndEcCodeOrderByJourDescCreeLeDesc(UUID anneeId, String ecCode);

    boolean existsByGroupeId(UUID groupeId);

    boolean existsBySeanceId(UUID seanceId);
}
