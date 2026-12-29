package com.gestionscolaire.repository;

import com.gestionscolaire.model.Note;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NoteRepository extends JpaRepository<Note, UUID> {

    List<Note> findByEvaluationId(UUID evaluationId);

    /** Évaluation, élève, statut et note, sans charger les fiches. */
    @Query("SELECT n.evaluation.id, n.eleve.id, n.statut, n.valeur FROM Note n WHERE n.evaluation.id IN :evaluations")
    List<Object[]> valeurs(@Param("evaluations") List<UUID> evaluations);

    /** Notes de ces élèves sur la période, quelle que soit la classe où ils les ont eues. */
    @Query("SELECT n FROM Note n JOIN FETCH n.evaluation e JOIN FETCH e.matiere WHERE e.periode.id = :periode AND n.eleve.id IN :eleves")
    List<Note> dePeriode(@Param("periode") UUID periode, @Param("eleves") List<UUID> eleves);

    Optional<Note> findByEvaluationIdAndEleveId(UUID evaluationId, UUID eleveId);

    List<Note> findByEleveId(UUID eleveId);

    Page<Note> findByEleveId(UUID eleveId, Pageable pageable);

    List<Note> findByEleveIdAndEtablissementId(UUID eleveId, UUID etablissementId);

    Page<Note> findByEleveIdAndEtablissementId(UUID eleveId, UUID etablissementId, Pageable pageable);

    /** Toutes les notes d'un élève pour une matière et une période, utile au calcul de moyenne. */
    @Query("""
            SELECT n FROM Note n
            WHERE n.eleve.id = :eleveId
              AND n.evaluation.matiere.id = :matiereId
              AND n.evaluation.periode.id = :periodeId
            """)
    List<Note> findByEleveMatierePeriode(@Param("eleveId") UUID eleveId,
                                          @Param("matiereId") UUID matiereId,
                                          @Param("periodeId") UUID periodeId);

    /** Requête native délibérée - cf. EleveRepository.findSupprimes pour l'explication complète. */
    @Query(value = "SELECT * FROM note WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<Note> findSupprimes(@Param("etablissementId") UUID etablissementId);

    @Modifying
    @Query(value = "UPDATE note SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);
}
