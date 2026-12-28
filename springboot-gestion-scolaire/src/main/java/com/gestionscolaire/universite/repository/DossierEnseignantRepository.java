package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DossierEnseignant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DossierEnseignantRepository extends JpaRepository<DossierEnseignant, UUID> {

    List<DossierEnseignant> findByEtablissementId(UUID etablissementId);
}
