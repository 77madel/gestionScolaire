package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Relance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RelanceRepository extends JpaRepository<Relance, UUID> {

    List<Relance> findByInscriptionIdInOrderByEnvoyeeLeDesc(Collection<UUID> inscriptionIds);
}
