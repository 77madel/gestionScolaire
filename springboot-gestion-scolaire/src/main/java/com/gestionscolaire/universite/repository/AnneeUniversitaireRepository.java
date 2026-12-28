package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.AnneeUniversitaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AnneeUniversitaireRepository extends JpaRepository<AnneeUniversitaire, UUID> {

    List<AnneeUniversitaire> findByEtablissementId(UUID etablissementId);
}
