package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface PreinscriptionRepository extends JpaRepository<Preinscription, UUID> {

    @EntityGraph(attributePaths = "niveau")
    Page<Preinscription> findByEtablissementIdAndStatutOrderByDeposeeLe(UUID etablissementId, StatutPreinscription statut, Pageable pageable);

    @EntityGraph(attributePaths = "niveau")
    Optional<Preinscription> findByEtablissementIdAndNumero(UUID etablissementId, String numero);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutPreinscription statut);

    long countByEtablissementIdAndDeposeeLeAfter(UUID etablissementId, LocalDateTime depuis);

    @Query(value = "SELECT coalesce(max(substring(numero from 8)::int), 0) FROM preinscription WHERE etablissement_id = :etablissementId AND numero LIKE :debut || '%'", nativeQuery = true)
    int dernierNumero(@Param("etablissementId") UUID etablissementId, @Param("debut") String debut);

    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext('preinscription-' || CAST(:etablissementId AS text)))", nativeQuery = true)
    Integer verrouiller(@Param("etablissementId") UUID etablissementId);

    List<Preinscription> findByEtablissementIdAndStatutNotAndDeposeeLeBefore(UUID etablissementId, StatutPreinscription statut, LocalDateTime limite);
}
