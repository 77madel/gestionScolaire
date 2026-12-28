package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.JuryPoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JuryPointRepository extends JpaRepository<JuryPoint, UUID> {

    List<JuryPoint> findByJuryId(UUID juryId);

    List<JuryPoint> findByInscriptionIdIn(Collection<UUID> inscriptionIds);
}
