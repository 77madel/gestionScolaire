package com.gestionscolaire.repository;

import com.gestionscolaire.model.AtoutVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AtoutVitrineRepository extends JpaRepository<AtoutVitrine, UUID> {
    List<AtoutVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
