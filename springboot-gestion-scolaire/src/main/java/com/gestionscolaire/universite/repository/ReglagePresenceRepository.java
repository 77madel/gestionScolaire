package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglagePresence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglagePresenceRepository extends JpaRepository<ReglagePresence, UUID> {
}
