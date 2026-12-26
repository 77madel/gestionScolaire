package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.FondDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface FondDocumentRepository extends JpaRepository<FondDocument, UUID> {

    Optional<FondDocument> findByIdAndEtablissementId(UUID id, UUID etablissementId);

    /** Retire les essais : ni un modèle ni un document édité ne s'en sert. */
    @Modifying
    @Query("DELETE FROM FondDocument f WHERE f.etablissementId = :etablissementId AND f.deposeLe < :avant "
            + "AND NOT EXISTS (SELECT 1 FROM ModeleDocument m WHERE m.fondId = f.id) AND NOT EXISTS (SELECT 1 FROM DocumentOfficiel d WHERE d.fondId = f.id)")
    void retirerInutiles(UUID etablissementId, LocalDateTime avant);
}
