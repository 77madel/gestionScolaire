package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Ecue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EcueRepository extends JpaRepository<Ecue, UUID> {
    List<Ecue> findByUeIdOrderByLibelleAsc(UUID ueId);

    List<Ecue> findByUeIdIn(Collection<UUID> ueIds);
}
