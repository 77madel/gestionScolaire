package com.gestionscolaire.repository;

import com.gestionscolaire.model.FormationVitrine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FormationVitrineRepository extends JpaRepository<FormationVitrine, UUID> {
    List<FormationVitrine> findByEtablissementIdOrderByOrdreAsc(UUID etablissementId);
}
