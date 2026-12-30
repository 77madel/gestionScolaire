package com.gestionscolaire.repository;

import com.gestionscolaire.model.Evaluation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    String DETAILS = "SELECT e FROM Evaluation e JOIN FETCH e.periode p JOIN FETCH e.classe c JOIN FETCH e.matiere m WHERE p.anneeScolaire.id = :annee AND ";

    @Query(DETAILS + "e.enseignant.id = :enseignant ORDER BY e.date DESC, m.libelle")
    List<Evaluation> deLEnseignant(@Param("enseignant") UUID enseignant, @Param("annee") UUID annee);

    @Query(DETAILS + "c.id = :classe AND e.etablissementId = :ecole ORDER BY e.date DESC, m.libelle")
    List<Evaluation> deLaClasse(@Param("classe") UUID classe, @Param("annee") UUID annee, @Param("ecole") UUID ecole);

    /** Deux feuilles de la même évaluation s'enregistrent l'une après l'autre. */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext('feuille-notes-' || CAST(:id AS text)))", nativeQuery = true)
    Integer verrouiller(@Param("id") UUID id);

    /** (classe, évaluations, cases remplies) d'une période. */
    @Query("SELECT e.classe.id, COUNT(DISTINCT e.id), COUNT(n.id) FROM Evaluation e LEFT JOIN Note n ON n.evaluation.id = e.id WHERE e.periode.id = :periode AND e.etablissementId = :ecole GROUP BY e.classe.id")
    List<Object[]> remplissage(@Param("periode") UUID periode, @Param("ecole") UUID ecole);

    List<Evaluation> findByClasseIdAndPeriodeId(UUID classeId, UUID periodeId);

    List<Evaluation> findByClasseIdAndPeriodeIdAndEtablissementId(UUID classeId, UUID periodeId, UUID etablissementId);

    List<Evaluation> findByEnseignantIdAndPeriodeId(UUID enseignantId, UUID periodeId);

    List<Evaluation> findByMatiereIdAndClasseIdAndPeriodeId(UUID matiereId, UUID classeId, UUID periodeId);

    /** (classe, matière, évaluations, notes saisies) */
    @Query("SELECT e.classe.id, e.matiere.id, COUNT(DISTINCT e.id), COUNT(n.id) FROM Evaluation e LEFT JOIN Note n ON n.evaluation.id = e.id WHERE e.periode.id = :periode AND e.etablissementId = :ecole GROUP BY e.classe.id, e.matiere.id")
    List<Object[]> remplissageParMatiere(@Param("periode") UUID periode, @Param("ecole") UUID ecole);
}
