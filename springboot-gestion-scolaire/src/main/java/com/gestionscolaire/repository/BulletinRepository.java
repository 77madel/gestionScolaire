package com.gestionscolaire.repository;

import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.enums.StatutBulletin;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BulletinRepository extends JpaRepository<Bulletin, UUID> {

    /**
     * Charge élève/classe/période en même temps que le bulletin : évite les
     * LazyInitializationException quand le contrôleur accède à ces associations après la fin
     * de la transaction readOnly du service (open-in-view=false) - ex. téléchargement du PDF.
     */
    @Override
    @EntityGraph(attributePaths = {"eleve", "classe", "periode"})
    Optional<Bulletin> findById(UUID id);

    List<Bulletin> findByEleveIdOrderByPeriodeIdDescVersionDesc(UUID eleveId);

    Page<Bulletin> findByEleveId(UUID eleveId, Pageable pageable);

    List<Bulletin> findByEleveIdAndEtablissementIdOrderByPeriodeIdDescVersionDesc(UUID eleveId, UUID etablissementId);

    Page<Bulletin> findByEleveIdAndEtablissementId(UUID eleveId, UUID etablissementId, Pageable pageable);

    /**
     * Vue élève/parent (self-service) : seul le dernier bulletin publié de chaque période est
     * visible - cf. COM-03. Si une période a été corrigée après publication (nouvelle version
     * elle-même publiée), l'ancienne version publiée reste en base pour l'historique administratif
     * mais n'est plus montrée à la famille, qui ne doit voir que le document à jour.
     */
    @Query(value = "SELECT b FROM Bulletin b WHERE b.eleve.id = :eleveId AND b.statut = :statut "
            + "AND b.version = (SELECT MAX(b2.version) FROM Bulletin b2 "
            + "WHERE b2.eleve.id = b.eleve.id AND b2.periode.id = b.periode.id AND b2.statut = :statut)",
            countQuery = "SELECT COUNT(b) FROM Bulletin b WHERE b.eleve.id = :eleveId AND b.statut = :statut "
            + "AND b.version = (SELECT MAX(b2.version) FROM Bulletin b2 "
            + "WHERE b2.eleve.id = b.eleve.id AND b2.periode.id = b.periode.id AND b2.statut = :statut)")
    Page<Bulletin> findDernieresVersionsPubliees(@Param("eleveId") UUID eleveId, @Param("statut") StatutBulletin statut, Pageable pageable);

    @Query(value = "SELECT b FROM Bulletin b WHERE b.eleve.id = :eleveId AND b.statut = :statut AND b.etablissementId = :etablissementId "
            + "AND b.version = (SELECT MAX(b2.version) FROM Bulletin b2 "
            + "WHERE b2.eleve.id = b.eleve.id AND b2.periode.id = b.periode.id AND b2.statut = :statut)",
            countQuery = "SELECT COUNT(b) FROM Bulletin b WHERE b.eleve.id = :eleveId AND b.statut = :statut AND b.etablissementId = :etablissementId "
            + "AND b.version = (SELECT MAX(b2.version) FROM Bulletin b2 "
            + "WHERE b2.eleve.id = b.eleve.id AND b2.periode.id = b.periode.id AND b2.statut = :statut)")
    Page<Bulletin> findDernieresVersionsPubliees(@Param("eleveId") UUID eleveId, @Param("statut") StatutBulletin statut,
                                                  @Param("etablissementId") UUID etablissementId, Pageable pageable);

    Optional<Bulletin> findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(UUID eleveId, UUID periodeId);

    List<Bulletin> findByClasseIdAndPeriodeIdAndStatut(UUID classeId, UUID periodeId, StatutBulletin statut);

    List<Bulletin> findByClasseIdAndPeriodeIdOrderByRangAsc(UUID classeId, UUID periodeId);

    List<Bulletin> findByClasseIdAndPeriodeIdAndEtablissementIdOrderByRangAsc(UUID classeId, UUID periodeId, UUID etablissementId);

    /** Requête native délibérée - cf. EleveRepository.findSupprimes pour l'explication complète. */
    @Query(value = "SELECT * FROM bulletin WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<Bulletin> findSupprimes(@Param("etablissementId") UUID etablissementId);

    @Modifying
    @Query(value = "UPDATE bulletin SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);

    /** (élève, dernière moyenne publiée) */
    @Query(value = "SELECT DISTINCT ON (eleve_id) eleve_id, moyenne_generale FROM bulletin WHERE eleve_id IN (:eleveIds) AND statut = 'PUBLIE' AND moyenne_generale IS NOT NULL AND supprime = false "
            + "ORDER BY eleve_id, date_generation DESC", nativeQuery = true)
    List<Object[]> dernieresMoyennes(@Param("eleveIds") java.util.Collection<UUID> eleveIds);

    /** Dernière version publiée de chaque période de l'année, dans l'ordre. */
    @Query("SELECT b FROM Bulletin b JOIN FETCH b.periode p JOIN FETCH b.classe WHERE b.eleve.id = :eleveId AND p.anneeScolaire.id = :anneeId AND b.statut = com.gestionscolaire.model.enums.StatutBulletin.PUBLIE "
            + "AND b.version = (SELECT MAX(b2.version) FROM Bulletin b2 WHERE b2.eleve.id = b.eleve.id AND b2.periode.id = p.id AND b2.statut = com.gestionscolaire.model.enums.StatutBulletin.PUBLIE) ORDER BY p.dateDebut")
    List<Bulletin> publiesDeLAnnee(@Param("eleveId") UUID eleveId, @Param("anneeId") UUID anneeId);

    /** (élève, points perdus entre ses deux derniers bulletins publiés de l'année) */
    @Query(value = "SELECT eleve_id, avant - moyenne_generale FROM (SELECT b.eleve_id, b.moyenne_generale, LAG(b.moyenne_generale) OVER w AS avant, ROW_NUMBER() OVER (PARTITION BY b.eleve_id ORDER BY p.date_debut DESC) AS rang "
            + "FROM bulletin b JOIN periode p ON p.id = b.periode_id WHERE p.annee_scolaire_id = :anneeId AND b.statut = 'PUBLIE' AND b.moyenne_generale IS NOT NULL AND b.supprime = false "
            + "WINDOW w AS (PARTITION BY b.eleve_id ORDER BY p.date_debut)) x WHERE rang = 1 AND avant - moyenne_generale >= :baisse", nativeQuery = true)
    List<Object[]> baisses(@Param("anneeId") UUID anneeId, @Param("baisse") java.math.BigDecimal baisse);
}
