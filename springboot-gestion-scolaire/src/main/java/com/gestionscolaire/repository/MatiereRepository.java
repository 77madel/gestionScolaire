package com.gestionscolaire.repository;

import com.gestionscolaire.model.Matiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MatiereRepository extends JpaRepository<Matiere, UUID> {

    Optional<Matiere> findByCode(String code);

    Optional<Matiere> findByLibelleIgnoreCase(String libelle);
}
