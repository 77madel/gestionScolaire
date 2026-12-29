package com.gestionscolaire.repository;

import com.gestionscolaire.model.ModeleDocumentScolaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ModeleDocumentScolaireRepository extends JpaRepository<ModeleDocumentScolaire, ModeleDocumentScolaire.Cle> {

    List<ModeleDocumentScolaire> findByEtablissementId(UUID etablissementId);
}
