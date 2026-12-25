package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.JourFerie;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JourFerieRepository extends JpaRepository<JourFerie, UUID> {

    List<JourFerie> findByEtablissementIdOrderByDebutAsc(UUID etablissementId);
}
