package com.gestionscolaire.repository;

import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AbsenceRepository extends JpaRepository<Absence, UUID> {

    List<Absence> findByEleveIdAndDateBetween(UUID eleveId, LocalDate debut, LocalDate fin);

    /** Historique complet pour le journal d'absences de l'espace élève/parent - créneau/matière/enseignant préchargés pour éviter le lazy loading hors transaction. */
    @EntityGraph(attributePaths = {"creneau", "creneau.matiere", "creneau.enseignant"})
    List<Absence> findByEleveIdOrderByDateDesc(UUID eleveId);

    Page<Absence> findByEleveIdAndDateBetween(UUID eleveId, LocalDate debut, LocalDate fin, Pageable pageable);

    List<Absence> findByEleveIdAndDateBetweenAndEtablissementId(UUID eleveId, LocalDate debut, LocalDate fin, UUID etablissementId);

    Page<Absence> findByEleveIdAndDateBetweenAndEtablissementId(UUID eleveId, LocalDate debut, LocalDate fin, UUID etablissementId, Pageable pageable);

    List<Absence> findByEleveIdAndStatutJustification(UUID eleveId, StatutJustification statutJustification);

    /** "Non justifiée" = pas encore validée (NON_JUSTIFIE ou EN_ATTENTE d'un justificatif) - cf. ABS-05. */
    long countByEleveIdAndStatutJustificationNot(UUID eleveId, StatutJustification statutJustification);

    long countByEleveIdAndStatutJustificationNotAndDateBetween(UUID eleveId, StatutJustification statutJustification,
                                                                  LocalDate debut, LocalDate fin);

    /** Décompte par type (absence/retard) utilisé pour les seuils d'alerte d'assiduité - cf. ABS-05. */
    long countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(UUID eleveId, TypeAbsence type,
                                                                         StatutJustification statutJustification,
                                                                         LocalDate debut, LocalDate fin);

    /** Décompte par type et statut exact (ex. absences justifiées) utilisé pour l'état récapitulatif d'assiduité - cf. ABS-07. */
    long countByEleveIdAndTypeAndStatutJustificationAndDateBetween(UUID eleveId, TypeAbsence type,
                                                                      StatutJustification statutJustification,
                                                                      LocalDate debut, LocalDate fin);

    List<Absence> findByCreneauId(UUID creneauId);

    /** Absences/retards non justifiés de toute l'année scolaire (toutes classes confondues) - cf. STA-01. */
    @Query("""
            SELECT COUNT(a) FROM Absence a
            WHERE a.creneau.classe.anneeScolaire.id = :anneeScolaireId
              AND a.type IN (com.gestionscolaire.model.enums.TypeAbsence.ABSENCE, com.gestionscolaire.model.enums.TypeAbsence.RETARD)
              AND a.statutJustification <> com.gestionscolaire.model.enums.StatutJustification.JUSTIFIE
            """)
    long countAbsencesNonJustifieesAnnee(@Param("anneeScolaireId") UUID anneeScolaireId);

    /** Appel déjà enregistré pour un créneau et une date donnés - cf. ABS-01. */
    List<Absence> findByCreneauIdAndDateAndTypeIn(UUID creneauId, LocalDate date, List<TypeAbsence> types);

    List<Absence> findByCreneauIdAndDateAndTypeInAndEtablissementId(UUID creneauId, LocalDate date, List<TypeAbsence> types, UUID etablissementId);

    /** Modifications ponctuelles (absence enseignant / remplacement / déplacement) d'une classe - cf. EDT-06. */
    @Query("""
            SELECT a FROM Absence a
            WHERE a.creneau.classe.id = :classeId
              AND a.type IN (com.gestionscolaire.model.enums.TypeAbsence.ABSENCE_ENSEIGNANT,
                              com.gestionscolaire.model.enums.TypeAbsence.REMPLACEMENT,
                              com.gestionscolaire.model.enums.TypeAbsence.DEPLACEMENT)
              AND a.date BETWEEN :debut AND :fin
            ORDER BY a.date
            """)
    List<Absence> findModificationsPonctuellesClasse(@Param("classeId") UUID classeId,
                                                        @Param("debut") LocalDate debut,
                                                        @Param("fin") LocalDate fin);

    /** Variante filtrée par établissement de findModificationsPonctuellesClasse - cf. docs/MULTI_ETABLISSEMENT.md. */
    @Query("""
            SELECT a FROM Absence a
            WHERE a.creneau.classe.id = :classeId
              AND a.etablissementId = :etablissementId
              AND a.type IN (com.gestionscolaire.model.enums.TypeAbsence.ABSENCE_ENSEIGNANT,
                              com.gestionscolaire.model.enums.TypeAbsence.REMPLACEMENT,
                              com.gestionscolaire.model.enums.TypeAbsence.DEPLACEMENT)
              AND a.date BETWEEN :debut AND :fin
            ORDER BY a.date
            """)
    List<Absence> findModificationsPonctuellesClasse(@Param("classeId") UUID classeId,
                                                        @Param("debut") LocalDate debut,
                                                        @Param("fin") LocalDate fin,
                                                        @Param("etablissementId") UUID etablissementId);

    /** Empêche d'affecter deux fois le même remplaçant sur le même jour/heure - cf. EDT-06. */
    @Query("""
            SELECT a FROM Absence a
            WHERE a.enseignantRemplacant.id = :enseignantId
              AND a.type = com.gestionscolaire.model.enums.TypeAbsence.REMPLACEMENT
              AND a.date = :date
              AND (:excludeId IS NULL OR a.id <> :excludeId)
              AND a.creneau.heureDebut < :heureFin AND a.creneau.heureFin > :heureDebut
            """)
    List<Absence> findConflitsRemplacant(@Param("enseignantId") UUID enseignantId,
                                          @Param("date") LocalDate date,
                                          @Param("heureDebut") LocalTime heureDebut,
                                          @Param("heureFin") LocalTime heureFin,
                                          @Param("excludeId") UUID excludeId);

    /** Empêche de déplacer deux cours vers la même salle au même jour/heure - cf. EDT-06. */
    @Query("""
            SELECT a FROM Absence a
            WHERE a.nouvelleSalle.id = :salleId
              AND a.type = com.gestionscolaire.model.enums.TypeAbsence.DEPLACEMENT
              AND a.nouvelleDate = :date
              AND (:excludeId IS NULL OR a.id <> :excludeId)
              AND a.nouvelHeureDebut < :heureFin AND a.nouvelHeureFin > :heureDebut
            """)
    List<Absence> findConflitsDeplacementSalle(@Param("salleId") UUID salleId,
                                                @Param("date") LocalDate date,
                                                @Param("heureDebut") LocalTime heureDebut,
                                                @Param("heureFin") LocalTime heureFin,
                                                @Param("excludeId") UUID excludeId);
}
