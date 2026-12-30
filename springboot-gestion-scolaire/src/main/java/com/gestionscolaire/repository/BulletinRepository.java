package com.gestionscolaire.repository;

import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.enums.StatutBulletin;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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

    Optional<Bulletin> findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(UUID eleveId, UUID periodeId);

    /** Un seul calcul à la fois pour une classe et une période, jusqu'à la fin de la transaction. */
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtextextended(:cle, 0)) AS text)", nativeQuery = true)
    String verrouiller(@Param("cle") String cle);

    @Query("SELECT b FROM Bulletin b WHERE b.eleve.id IN :eleves AND b.periode.id = :periode "
            + "AND b.version = (SELECT MAX(x.version) FROM Bulletin x WHERE x.eleve.id = b.eleve.id AND x.periode.id = b.periode.id)")
    List<Bulletin> dernieresVersions(@Param("eleves") List<UUID> eleves, @Param("periode") UUID periode);

    @EntityGraph(attributePaths = {"periode"})
    @Query("SELECT b FROM Bulletin b WHERE b.eleve.id IN :eleves AND b.periode.anneeScolaire.id = :annee "
            + "AND b.version = (SELECT MAX(x.version) FROM Bulletin x WHERE x.eleve.id = b.eleve.id AND x.periode.id = b.periode.id)")
    List<Bulletin> dernieresDeLAnnee(@Param("eleves") List<UUID> eleves, @Param("annee") UUID annee);

    @Query("SELECT b FROM Bulletin b WHERE b.eleve.id = :eleve AND b.periode.id = :periode AND b.statut = com.gestionscolaire.model.enums.StatutBulletin.PUBLIE")
    Optional<Bulletin> publie(@Param("eleve") UUID eleve, @Param("periode") UUID periode);

    /** Du plus récent au plus ancien, toutes versions. */
    @Query("SELECT b FROM Bulletin b JOIN FETCH b.eleve JOIN FETCH b.classe JOIN FETCH b.periode p JOIN FETCH p.anneeScolaire WHERE b.eleve.id = :eleve AND b.etablissementId = :ecole ORDER BY p.dateDebut DESC, b.version DESC")
    List<Bulletin> historique(@Param("eleve") UUID eleve, @Param("ecole") UUID ecole);

    /** Toutes les versions, la plus récente d'abord pour chaque élève. */
    @EntityGraph(attributePaths = {"eleve"})
    @Query("SELECT b FROM Bulletin b WHERE b.classe.id = :classe AND b.periode.id = :periode AND b.etablissementId = :ecole ORDER BY b.eleve.nom, b.eleve.prenom, b.eleve.id, b.version DESC")
    List<Bulletin> deLaClasse(@Param("classe") UUID classe, @Param("periode") UUID periode, @Param("ecole") UUID ecole);

    /** (classe, état, remise, nombre), une seule ligne par élève : sa dernière version. */
    @Query("SELECT b.classe.id, b.statut, b.etatRemise, COUNT(b) FROM Bulletin b WHERE b.periode.id = :periode AND b.etablissementId = :ecole "
            + "AND b.version = (SELECT MAX(x.version) FROM Bulletin x WHERE x.eleve.id = b.eleve.id AND x.periode.id = b.periode.id) GROUP BY b.classe.id, b.statut, b.etatRemise")
    List<Object[]> compter(@Param("periode") UUID periode, @Param("ecole") UUID ecole);

    @EntityGraph(attributePaths = {"eleve", "classe", "periode.anneeScolaire"})
    List<Bulletin> findByEtablissementIdAndStatutAndEtatRemiseOrderByPublieLeDesc(UUID ecole, StatutBulletin statut, com.gestionscolaire.model.enums.EtatRemise remise);

    @EntityGraph(attributePaths = {"eleve", "classe", "periode.anneeScolaire"})
    List<Bulletin> findByEleveIdAndStatutAndEtatRemise(UUID eleve, StatutBulletin statut, com.gestionscolaire.model.enums.EtatRemise remise);

    @EntityGraph(attributePaths = {"eleve", "periode.anneeScolaire"})
    List<Bulletin> findByEleveIdAndStatutOrderByPublieLeDesc(UUID eleve, StatutBulletin statut);

    @EntityGraph(attributePaths = {"eleve", "periode.anneeScolaire"})
    Optional<Bulletin> findByCodeVerification(String code);

    @Query("SELECT DISTINCT b.etablissementId FROM Bulletin b WHERE b.statut = com.gestionscolaire.model.enums.StatutBulletin.PUBLIE AND b.etatRemise = com.gestionscolaire.model.enums.EtatRemise.RETENU")
    List<UUID> ecolesAvecRetenus();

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

    /** (classe, moyenne générale, état) d'une période : la dernière version de chaque élève. */
    @Query("SELECT b.classe.id, b.moyenneGenerale, b.statut FROM Bulletin b WHERE b.periode.id = :periode AND b.etablissementId = :ecole AND b.moyenneGenerale IS NOT NULL "
            + "AND b.version = (SELECT MAX(x.version) FROM Bulletin x WHERE x.eleve.id = b.eleve.id AND x.periode.id = b.periode.id)")
    List<Object[]> moyennesDeLaPeriode(@Param("periode") UUID periode, @Param("ecole") UUID ecole);

    /** (année, élève, classe, moyenne générale) de tous les bulletins publiés de l'école. */
    @Query("SELECT b.periode.anneeScolaire.id, b.eleve.id, b.classe.id, b.moyenneGenerale FROM Bulletin b WHERE b.etablissementId = :ecole AND b.moyenneGenerale IS NOT NULL "
            + "AND b.statut = com.gestionscolaire.model.enums.StatutBulletin.PUBLIE")
    List<Object[]> moyennesPubliees(@Param("ecole") UUID ecole);
}
