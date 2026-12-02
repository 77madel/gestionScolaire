package com.gestionscolaire.repository;

import com.gestionscolaire.model.Salle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SalleRepository extends JpaRepository<Salle, UUID> {

    List<Salle> findByEtablissementId(UUID etablissementId);

    Optional<Salle> findByNom(String nom);
}
