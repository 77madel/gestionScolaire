package com.gestionscolaire.repository;

import com.gestionscolaire.model.DemandeDonnees;
import com.gestionscolaire.model.enums.StatutDemandeDonnees;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DemandeDonneesRepository extends JpaRepository<DemandeDonnees, UUID> {

    @EntityGraph(attributePaths = {"eleve", "traiteePar"})
    List<DemandeDonnees> findByEtablissementIdAndStatutOrderByRecueLe(UUID etablissementId, StatutDemandeDonnees statut);

    @EntityGraph(attributePaths = {"eleve", "traiteePar"})
    List<DemandeDonnees> findByEtablissementIdAndStatutNotOrderByTraiteeLeDesc(UUID etablissementId, StatutDemandeDonnees statut, Pageable page);

    @EntityGraph(attributePaths = {"eleve", "traiteePar"})
    List<DemandeDonnees> findByEleveIdAndDemandeurIdOrderByRecueLeDesc(UUID eleveId, UUID demandeurId);

    Optional<DemandeDonnees> findByIdAndEtablissementId(UUID id, UUID etablissementId);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutDemandeDonnees statut);

    long countByEtablissementIdAndStatutAndRecueLeBefore(UUID etablissementId, StatutDemandeDonnees statut, LocalDateTime avant);
}
