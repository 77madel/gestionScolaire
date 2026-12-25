package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ImportClasseur;
import com.gestionscolaire.universite.model.TypeImport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ImportClasseurRepository extends JpaRepository<ImportClasseur, UUID> {

    List<ImportClasseur> findByAnneeIdAndTypeOrderByImporteLeDesc(UUID anneeId, TypeImport type);

    List<ImportClasseur> findByCampagneIdOrderByImporteLeDesc(UUID campagneId);
}
