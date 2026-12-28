package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CanalReleve;
import com.gestionscolaire.universite.model.PaiementMobile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaiementMobileRepository extends JpaRepository<PaiementMobile, UUID> {

    List<PaiementMobile> findByEtablissementIdAndCanalOrderByJourDescReference(UUID etablissementId, CanalReleve canal);
}
