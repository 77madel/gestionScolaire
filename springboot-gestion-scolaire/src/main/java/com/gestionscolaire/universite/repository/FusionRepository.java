package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Fusion;
import com.gestionscolaire.universite.model.StatutFusion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FusionRepository extends JpaRepository<Fusion, UUID> {

    List<Fusion> findByEtablissementIdOrderByProposeeLeDesc(UUID etablissementId);

    List<Fusion> findByGardeIdAndStatut(UUID gardeId, StatutFusion statut);
}
