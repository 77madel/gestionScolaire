package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Sanction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SanctionRepository extends JpaRepository<Sanction, UUID> {

    List<Sanction> findByEtablissementIdOrderByDecideeLeDescSaisieLeDesc(UUID etablissementId);

    List<Sanction> findByEleveIdOrderByDecideeLeDescSaisieLeDesc(UUID eleveId);
}
