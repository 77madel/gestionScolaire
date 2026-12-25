package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Formation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FormationRepository extends JpaRepository<Formation, UUID> {

    List<Formation> findByEtablissementIdOrderByCode(UUID etablissementId);

    boolean existsByEtablissementIdAndCodeIgnoreCase(UUID etablissementId, String code);

    boolean existsByUniteId(UUID uniteId);

    boolean existsByUniteIdAndArchiveeFalse(UUID uniteId);
}
