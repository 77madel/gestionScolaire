package com.gestionscolaire.repository;

import com.gestionscolaire.model.Note;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NoteRepository extends JpaRepository<Note, UUID> {

    List<Note> findByEvaluationId(UUID evaluationId);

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
}
