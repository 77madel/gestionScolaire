package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SignatureImportee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface SignatureImporteeRepository extends JpaRepository<SignatureImportee, UUID> {

    Optional<SignatureImportee> findByIdAndEtablissementId(UUID id, UUID etablissementId);

    /** Retire celles dont ni un modèle ni un document édité ne se sert. */
    @Modifying
    @Query("DELETE FROM SignatureImportee s WHERE s.etablissementId = :etablissementId AND s.deposeLe < :avant "
            + "AND NOT EXISTS (SELECT 1 FROM ModeleDocument m WHERE m.signatureId = s.id OR m.secondeSignatureId = s.id) "
            + "AND NOT EXISTS (SELECT 1 FROM DocumentOfficiel d WHERE d.signatureId = s.id) AND NOT EXISTS (SELECT 1 FROM DocumentOfficiel d WHERE d.secondeSignatureId = s.id)")
    void retirerInutiles(UUID etablissementId, LocalDateTime avant);
}
