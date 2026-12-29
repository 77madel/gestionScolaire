package com.gestionscolaire.repository;

import com.gestionscolaire.model.PosteCaisse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PosteCaisseRepository extends JpaRepository<PosteCaisse, UUID> {

    Optional<PosteCaisse> findByEtablissementIdAndAppareil(UUID etablissementId, UUID appareil);

    List<PosteCaisse> findByEtablissementIdOrderByCreeLe(UUID etablissementId);

    /** Deux appareils ne prennent pas la même lettre. */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext('poste-caisse-' || CAST(:etablissementId AS text)))", nativeQuery = true)
    Integer verrouiller(@Param("etablissementId") UUID etablissementId);
}
