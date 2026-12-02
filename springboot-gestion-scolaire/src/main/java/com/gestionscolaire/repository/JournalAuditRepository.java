package com.gestionscolaire.repository;

import com.gestionscolaire.model.JournalAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface JournalAuditRepository extends JpaRepository<JournalAudit, UUID> {

    List<JournalAudit> findByUtilisateurIdOrderByDateActionDesc(UUID utilisateurId);

    Page<JournalAudit> findByUtilisateurId(UUID utilisateurId, Pageable pageable);

    List<JournalAudit> findByEntiteConcerneeAndIdEntiteOrderByDateActionDesc(String entiteConcernee, UUID idEntite);

    Page<JournalAudit> findByEntiteConcerneeAndIdEntite(String entiteConcernee, UUID idEntite, Pageable pageable);

    List<JournalAudit> findByUtilisateurIdAndEtablissementIdOrderByDateActionDesc(UUID utilisateurId, UUID etablissementId);

    Page<JournalAudit> findByUtilisateurIdAndEtablissementId(UUID utilisateurId, UUID etablissementId, Pageable pageable);

    List<JournalAudit> findByEntiteConcerneeAndIdEntiteAndEtablissementIdOrderByDateActionDesc(
            String entiteConcernee, UUID idEntite, UUID etablissementId);

    Page<JournalAudit> findByEntiteConcerneeAndIdEntiteAndEtablissementId(
            String entiteConcernee, UUID idEntite, UUID etablissementId, Pageable pageable);
}
