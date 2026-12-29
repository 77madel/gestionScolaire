package com.gestionscolaire.repository;

import com.gestionscolaire.model.InscriptionSansInternet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface InscriptionSansInternetRepository extends JpaRepository<InscriptionSansInternet, UUID> {

    /** La même fiche envoyée deux fois en même temps attend son tour. */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext('inscription-' || CAST(:id AS text)))", nativeQuery = true)
    Integer verrouiller(@Param("id") UUID id);
}
