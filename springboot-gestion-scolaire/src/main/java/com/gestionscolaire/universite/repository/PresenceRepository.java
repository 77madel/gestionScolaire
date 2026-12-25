package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Presence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PresenceRepository extends JpaRepository<Presence, UUID> {

    List<Presence> findBySeanceIdIn(Collection<UUID> seanceIds);

    List<Presence> findByInscriptionIdIn(Collection<UUID> inscriptionIds);

    boolean existsByInscriptionIdIn(Collection<UUID> inscriptionIds);
}
