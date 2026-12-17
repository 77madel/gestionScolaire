package com.gestionscolaire.repository;

import com.gestionscolaire.model.TemoignageVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TemoignageVitrineRepository extends JpaRepository<TemoignageVitrine, UUID> {
    List<TemoignageVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
