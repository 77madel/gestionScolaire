package com.gestionscolaire.repository;

import com.gestionscolaire.model.Evaluation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EvaluationRepository extends JpaRepository<Evaluation, UUID> {

    /**
     * Charge période/classe/matière/enseignant en même temps : évite la LazyInitializationException
     * quand l'entité est ensuite utilisée par un autre service transactionnel (ex. NoteController
     * résout l'évaluation avant d'appeler NoteService, dans une transaction différente - open-in-view=false).
     */
    @Override
    @EntityGraph(attributePaths = {"periode", "classe", "matiere", "enseignant"})
    Optional<Evaluation> findById(UUID id);

    List<Evaluation> findByClasseIdAndPeriodeId(UUID classeId, UUID periodeId);

    List<Evaluation> findByClasseIdAndPeriodeIdAndEtablissementId(UUID classeId, UUID periodeId, UUID etablissementId);

    List<Evaluation> findByEnseignantIdAndPeriodeId(UUID enseignantId, UUID periodeId);

    List<Evaluation> findByMatiereIdAndClasseIdAndPeriodeId(UUID matiereId, UUID classeId, UUID periodeId);
}
