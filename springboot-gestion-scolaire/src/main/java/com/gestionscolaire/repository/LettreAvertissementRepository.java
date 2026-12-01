package com.gestionscolaire.repository;

import com.gestionscolaire.model.LettreAvertissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LettreAvertissementRepository extends JpaRepository<LettreAvertissement, UUID> {

    List<LettreAvertissement> findByEleveIdOrderByDateGenerationDesc(UUID eleveId);
}
