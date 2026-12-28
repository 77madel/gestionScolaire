package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SeanceGroupe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SeanceGroupeRepository extends JpaRepository<SeanceGroupe, UUID> {

    List<SeanceGroupe> findBySeanceIdIn(Collection<UUID> seanceIds);

    List<SeanceGroupe> findByGroupeIdIn(Collection<UUID> groupeIds);

    boolean existsByGroupeId(UUID groupeId);
}
