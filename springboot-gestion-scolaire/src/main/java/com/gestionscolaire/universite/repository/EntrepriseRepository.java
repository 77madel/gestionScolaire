package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Entreprise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EntrepriseRepository extends JpaRepository<Entreprise, UUID> {

    List<Entreprise> findByEtablissementIdOrderByNom(UUID etablissementId);

    boolean existsByEtablissementIdAndNomIgnoreCase(UUID etablissementId, String nom);
}
