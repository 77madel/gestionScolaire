package com.gestionscolaire.repository;

import com.gestionscolaire.model.Signalement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SignalementRepository extends JpaRepository<Signalement, UUID> {

    List<Signalement> findByDestinataireIdOrderByRecuLeDesc(UUID destinataireId);
}
