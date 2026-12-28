package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.MembreSoutenance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MembreSoutenanceRepository extends JpaRepository<MembreSoutenance, UUID> {

    List<MembreSoutenance> findByMemoireIdInOrderByPosition(Collection<UUID> memoireIds);

    List<MembreSoutenance> findByEnseignantId(UUID enseignantId);
}
