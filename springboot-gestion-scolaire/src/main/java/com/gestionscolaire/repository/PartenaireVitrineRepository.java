package com.gestionscolaire.repository;

import com.gestionscolaire.model.PartenaireVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PartenaireVitrineRepository extends JpaRepository<PartenaireVitrine, UUID> {
    List<PartenaireVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
