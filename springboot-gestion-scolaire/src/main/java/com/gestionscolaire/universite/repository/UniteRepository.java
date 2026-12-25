package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Unite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UniteRepository extends JpaRepository<Unite, UUID> {

    List<Unite> findByEtablissementIdOrderByCode(UUID etablissementId);

    boolean existsByEtablissementIdAndCodeIgnoreCase(UUID etablissementId, String code);

    boolean existsByParentId(UUID parentId);

    boolean existsByParentIdAndArchiveeFalse(UUID parentId);
}
