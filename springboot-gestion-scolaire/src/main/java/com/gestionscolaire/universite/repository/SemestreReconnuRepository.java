package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SemestreReconnu;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SemestreReconnuRepository extends JpaRepository<SemestreReconnu, UUID> {

    List<SemestreReconnu> findByFormationIdAndEleveIdIn(UUID formationId, Collection<UUID> eleveIds);
}
