package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.Ouvrage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface OuvrageRepository extends JpaRepository<Ouvrage, UUID>, JpaSpecificationExecutor<Ouvrage> {

    boolean existsByEtablissementIdAndIsbnAndArchiveFalse(UUID etablissementId, String isbn);

    /** Mémoires remis à la bibliothèque qui n'ont pas encore de cote. */
    @Query("SELECT m FROM Memoire m WHERE m.etablissementId = :etablissementId AND m.transmisLe IS NOT NULL AND NOT EXISTS (SELECT o FROM Ouvrage o WHERE o.memoireId = m.id) ORDER BY m.transmisLe")
    List<Memoire> memoiresACataloguer(UUID etablissementId);
}
