package com.gestionscolaire.repository;

import com.gestionscolaire.model.Filiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FiliereRepository extends JpaRepository<Filiere, UUID> {

    List<Filiere> findByEtablissementId(UUID etablissementId);
}
