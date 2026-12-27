package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ModeleEtat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ModeleEtatRepository extends JpaRepository<ModeleEtat, UUID> {

    List<ModeleEtat> findByEtablissementIdOrderByTitreAsc(UUID etablissementId);
}
