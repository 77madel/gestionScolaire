package com.gestionscolaire.repository;

import com.gestionscolaire.model.JournalAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface JournalAuditRepository extends JpaRepository<JournalAudit, UUID> {

    List<JournalAudit> findByUtilisateurIdOrderByDateActionDesc(UUID utilisateurId);

    Page<JournalAudit> findByUtilisateurId(UUID utilisateurId, Pageable pageable);

    List<JournalAudit> findByEntiteConcerneeAndIdEntiteOrderByDateActionDesc(String entiteConcernee, UUID idEntite);

    Page<JournalAudit> findByEntiteConcerneeAndIdEntite(String entiteConcernee, UUID idEntite, Pageable pageable);

    List<JournalAudit> findByUtilisateurIdAndEtablissementIdOrderByDateActionDesc(UUID utilisateurId, UUID etablissementId);

    /** open-in-view=false : le nom de l'auteur affiché côté frontend exige un chargement eager. */
    @EntityGraph(attributePaths = "utilisateur")
    Page<JournalAudit> findByUtilisateurIdAndEtablissementId(UUID utilisateurId, UUID etablissementId, Pageable pageable);

    List<JournalAudit> findByEntiteConcerneeAndIdEntiteAndEtablissementIdOrderByDateActionDesc(
            String entiteConcernee, UUID idEntite, UUID etablissementId);

    @EntityGraph(attributePaths = "utilisateur")
    Page<JournalAudit> findByEntiteConcerneeAndIdEntiteAndEtablissementId(
            String entiteConcernee, UUID idEntite, UUID etablissementId, Pageable pageable);

    /**
     * Vue transversale (tous établissements) réservée au SUPER_ADMIN - cf. JournalAuditController.
     * Volontairement sans filtre implicite par TenantContext : chaque paramètre null désactive son
     * propre critère, ce qui permet au SUPER_ADMIN de tout voir ou de restreindre à la carte.
     * depuis/jusqua sont bornés à des sentinelles par JournalAuditServiceImpl (jamais null ici) :
     * PostgreSQL ne sait pas déterminer le type d'un paramètre timestamp null utilisé seulement
     * dans un "? IS NULL" (contrairement aux UUID/texte ci-dessus), d'où l'erreur JDBC sinon.
     */
    @Query("SELECT j FROM JournalAudit j LEFT JOIN FETCH j.utilisateur WHERE "
            + "(:etablissementId IS NULL OR j.etablissementId = :etablissementId) AND "
            + "(:utilisateurId IS NULL OR j.utilisateur.id = :utilisateurId) AND "
            + "(:action IS NULL OR j.action = :action) AND "
            + "(:entiteConcernee IS NULL OR j.entiteConcernee = :entiteConcernee) AND "
            + "j.dateAction >= :depuis AND j.dateAction <= :jusqua "
            + "ORDER BY j.dateAction DESC")
    Page<JournalAudit> rechercherPourPlateforme(@Param("etablissementId") UUID etablissementId,
            @Param("utilisateurId") UUID utilisateurId, @Param("action") String action,
            @Param("entiteConcernee") String entiteConcernee, @Param("depuis") LocalDateTime depuis,
            @Param("jusqua") LocalDateTime jusqua, Pageable pageable);
}
