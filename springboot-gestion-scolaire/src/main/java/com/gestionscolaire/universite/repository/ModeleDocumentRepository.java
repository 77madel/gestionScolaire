package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ModeleDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ModeleDocumentRepository extends JpaRepository<ModeleDocument, UUID> {

    List<ModeleDocument> findByEtablissementId(UUID etablissementId);
}
