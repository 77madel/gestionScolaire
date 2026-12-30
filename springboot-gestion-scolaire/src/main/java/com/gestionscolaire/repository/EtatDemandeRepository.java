package com.gestionscolaire.repository;

import com.gestionscolaire.model.EtatDemande;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EtatDemandeRepository extends JpaRepository<EtatDemande, UUID> {

    @EntityGraph(attributePaths = {"anneeScolaire", "transmisPar"})
    List<EtatDemande> findByEtablissementIdOrderByDateSituationDesc(UUID etablissementId);

    @EntityGraph(attributePaths = {"anneeScolaire", "transmisPar"})
    Optional<EtatDemande> findByIdAndEtablissementId(UUID id, UUID etablissementId);

    /** Pas encore envoyés, le plus pressé d'abord. */
    @Query("SELECT e FROM EtatDemande e WHERE e.etablissementId = :ecole AND e.transmisLe IS NULL ORDER BY e.aRendreLe")
    List<EtatDemande> aEnvoyer(@Param("ecole") UUID ecole);
}
