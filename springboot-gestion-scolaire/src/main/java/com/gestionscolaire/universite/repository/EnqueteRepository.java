package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Enquete;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EnqueteRepository extends JpaRepository<Enquete, UUID> {

    List<Enquete> findByAnneeIdOrderByDebutDesc(UUID anneeId);

    List<Enquete> findByEtablissementIdAndConclueLeIsNull(UUID etablissementId);

    List<Enquete> findByEtablissementIdAndConclueLeIsNotNullOrderByDebutDesc(UUID etablissementId);
}
