package com.gestionscolaire.repository;

import com.gestionscolaire.model.ChiffreCleVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChiffreCleVitrineRepository extends JpaRepository<ChiffreCleVitrine, UUID> {
    List<ChiffreCleVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
