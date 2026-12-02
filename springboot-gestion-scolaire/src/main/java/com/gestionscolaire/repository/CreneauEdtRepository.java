package com.gestionscolaire.repository;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.JourSemaine;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface CreneauEdtRepository extends JpaRepository<CreneauEdt, UUID> {

    /**
     * Précharge la matière : évite une LazyInitializationException quand l'absence/le créneau
     * chargé ici (ex. AbsenceController.toEntity) est ensuite lu par un autre service dans une
     * transaction distincte (ex. message de notification du fil d'actualité) - cf. "Fil d'actualité".
     */
    @Override
    @EntityGraph(attributePaths = {"matiere"})
    java.util.Optional<CreneauEdt> findById(UUID id);

    /**
     * Charge classe/matière/enseignant/salle en même temps : évite les LazyInitializationException
     * quand ces associations sont lues après coup (ex. export PDF - cf. EDT-07) une fois la
     * transaction du service fermée (open-in-view=false).
     */
    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findByClasseIdAndAnneeScolaireId(UUID classeId, UUID anneeScolaireId);

    /** Charge tout l'EDT de l'année en une requête - sert à la génération automatique (cf. EDT-01). */
    List<CreneauEdt> findByAnneeScolaireId(UUID anneeScolaireId);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findByEnseignantIdAndAnneeScolaireId(UUID enseignantId, UUID anneeScolaireId);

    /** Emploi du temps consulté par salle - cf. EDT-05. */
    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findBySalleIdAndAnneeScolaireId(UUID salleId, UUID anneeScolaireId);

    List<CreneauEdt> findByEnseignantIdAndJourSemaine(UUID enseignantId, JourSemaine jourSemaine);

    /** "Mes cours du jour" d'un enseignant - cf. ABS-01. */
    @EntityGraph(attributePaths = {"classe", "matiere", "salle"})
    List<CreneauEdt> findByEnseignantIdAndAnneeScolaireIdAndJourSemaine(UUID enseignantId, UUID anneeScolaireId, JourSemaine jourSemaine);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findByClasseIdAndAnneeScolaireIdAndEtablissementId(UUID classeId, UUID anneeScolaireId, UUID etablissementId);

    List<CreneauEdt> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findByEnseignantIdAndAnneeScolaireIdAndEtablissementId(UUID enseignantId, UUID anneeScolaireId, UUID etablissementId);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findBySalleIdAndAnneeScolaireIdAndEtablissementId(UUID salleId, UUID anneeScolaireId, UUID etablissementId);

    @EntityGraph(attributePaths = {"classe", "matiere", "salle"})
    List<CreneauEdt> findByEnseignantIdAndAnneeScolaireIdAndJourSemaineAndEtablissementId(
            UUID enseignantId, UUID anneeScolaireId, JourSemaine jourSemaine, UUID etablissementId);

    /**
     * Détecte les créneaux qui chevauchent un enseignant donné sur un jour donné
     * (hors le créneau lui-même en cas de modification) - cf. règle de gestion EDT-02.
     */
    @Query("""
            SELECT c FROM CreneauEdt c
            WHERE c.enseignant.id = :enseignantId
              AND c.jourSemaine = :jour
              AND c.anneeScolaire.id = :anneeScolaireId
              AND (:excludeId IS NULL OR c.id <> :excludeId)
              AND c.heureDebut < :heureFin
              AND c.heureFin > :heureDebut
            """)
    List<CreneauEdt> findConflitsEnseignant(@Param("enseignantId") UUID enseignantId,
                                             @Param("jour") JourSemaine jour,
                                             @Param("anneeScolaireId") UUID anneeScolaireId,
                                             @Param("heureDebut") LocalTime heureDebut,
                                             @Param("heureFin") LocalTime heureFin,
                                             @Param("excludeId") UUID excludeId);

    /** Même principe pour vérifier qu'une salle n'est pas déjà occupée sur le créneau. */
    @Query("""
            SELECT c FROM CreneauEdt c
            WHERE c.salle.id = :salleId
              AND c.jourSemaine = :jour
              AND c.anneeScolaire.id = :anneeScolaireId
              AND (:excludeId IS NULL OR c.id <> :excludeId)
              AND c.heureDebut < :heureFin
              AND c.heureFin > :heureDebut
            """)
    List<CreneauEdt> findConflitsSalle(@Param("salleId") UUID salleId,
                                        @Param("jour") JourSemaine jour,
                                        @Param("anneeScolaireId") UUID anneeScolaireId,
                                        @Param("heureDebut") LocalTime heureDebut,
                                        @Param("heureFin") LocalTime heureFin,
                                        @Param("excludeId") UUID excludeId);

    /** Même principe pour vérifier qu'une classe n'a pas déjà cours sur le créneau. */
    @Query("""
            SELECT c FROM CreneauEdt c
            WHERE c.classe.id = :classeId
              AND c.jourSemaine = :jour
              AND c.anneeScolaire.id = :anneeScolaireId
              AND (:excludeId IS NULL OR c.id <> :excludeId)
              AND c.heureDebut < :heureFin
              AND c.heureFin > :heureDebut
            """)
    List<CreneauEdt> findConflitsClasse(@Param("classeId") UUID classeId,
                                         @Param("jour") JourSemaine jour,
                                         @Param("anneeScolaireId") UUID anneeScolaireId,
                                         @Param("heureDebut") LocalTime heureDebut,
                                         @Param("heureFin") LocalTime heureFin,
                                         @Param("excludeId") UUID excludeId);
}
