package com.gestionscolaire.repository;

import com.gestionscolaire.model.PhotoAccueilVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PhotoAccueilVitrineRepository extends JpaRepository<PhotoAccueilVitrine, UUID> {
    List<PhotoAccueilVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
