package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ArchiveDossier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ArchiveDossierRepository extends JpaRepository<ArchiveDossier, UUID> {

    List<ArchiveDossier> findByEtablissementIdOrderByArchiveLeDesc(UUID etablissementId);
}
