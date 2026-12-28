package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.RegleService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RegleServiceRepository extends JpaRepository<RegleService, UUID> {

    List<RegleService> findByEtablissementId(UUID etablissementId);
}
