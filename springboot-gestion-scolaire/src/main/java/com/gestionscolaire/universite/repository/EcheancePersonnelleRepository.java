package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EcheancePersonnelle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EcheancePersonnelleRepository extends JpaRepository<EcheancePersonnelle, UUID> {

    List<EcheancePersonnelle> findByInscriptionIdInOrderByEcheance(Collection<UUID> inscriptionIds);

    boolean existsByInscriptionId(UUID inscriptionId);
}
