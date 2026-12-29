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

    /** Absences (hors retards) non justifiées de toute l'année scolaire (toutes classes confondues) - cf. STA-01. */
    @Query("""
            SELECT COUNT(a) FROM Absence a
            WHERE a.creneau.classe.anneeScolaire.id = :anneeScolaireId
              AND a.type = com.gestionscolaire.model.enums.TypeAbsence.ABSENCE
              AND a.statutJustification <> com.gestionscolaire.model.enums.StatutJustification.JUSTIFIE
            """)
    long countAbsencesNonJustifieesAnnee(@Param("anneeScolaireId") UUID anneeScolaireId);

    /** Appel déjà enregistré pour un créneau et une date donnés - cf. ABS-01. */
    List<Absence> findByCreneauIdAndDateAndTypeIn(UUID creneauId, LocalDate date, List<TypeAbsence> types);

    List<Absence> findByCreneauIdAndDateAndTypeInAndEtablissementId(UUID creneauId, LocalDate date, List<TypeAbsence> types, UUID etablissementId);

    /** Cours remplacés, déplacés ou qui n'ont pas lieu entre ces deux jours, y compris ceux qui arrivent d'un autre jour (EDT-06). */
    @EntityGraph(attributePaths = {"creneau", "creneau.classe", "creneau.matiere", "creneau.enseignant", "creneau.salle", "enseignant", "enseignantRemplacant", "nouvelleSalle"})
    @Query("""
            SELECT a FROM Absence a
            WHERE a.etablissementId = :etablissementId
              AND a.type IN (com.gestionscolaire.model.enums.TypeAbsence.ABSENCE_ENSEIGNANT,
                              com.gestionscolaire.model.enums.TypeAbsence.REMPLACEMENT,
                              com.gestionscolaire.model.enums.TypeAbsence.DEPLACEMENT)
              AND (a.date BETWEEN :debut AND :fin OR a.nouvelleDate BETWEEN :debut AND :fin)
            ORDER BY a.date, a.creneau.heureDebut
            """)
    List<Absence> findModifications(@Param("etablissementId") UUID etablissementId, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    @EntityGraph(attributePaths = {"creneau"})
    @Query("SELECT a FROM Absence a WHERE a.etablissementId = :etablissementId AND a.creneau IS NOT NULL AND a.date >= :date")
    List<Absence> findSurCoursDepuis(@Param("etablissementId") UUID etablissementId, @Param("date") LocalDate date);

    /** Absences et retards d'élèves, avec le cours. */
    @EntityGraph(attributePaths = {"eleve", "creneau", "creneau.classe", "creneau.matiere", "appel", "appel.classe"})
    @Query("SELECT a FROM Absence a WHERE a.etablissementId = :etablissementId AND a.eleve IS NOT NULL AND a.date BETWEEN :debut AND :fin")
    List<Absence> findDesEleves(@Param("etablissementId") UUID etablissementId, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    @EntityGraph(attributePaths = {"eleve", "creneau", "creneau.matiere"})
    List<Absence> findByEtablissementIdAndEleveIsNotNullAndStatutJustificationOrderByDate(UUID etablissementId, StatutJustification statut);

    List<Absence> findByEleveIdAndDate(UUID eleveId, LocalDate date);

    /** Absences et retards de ces élèves, avec le cours. */
    @EntityGraph(attributePaths = {"creneau"})
    @Query("SELECT a FROM Absence a WHERE a.eleve.id IN :eleves AND a.date BETWEEN :debut AND :fin")
    List<Absence> deCesEleves(@Param("eleves") List<UUID> eleves, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);

    List<Absence> findByAppelId(UUID appelId);

    /** Élève, absences et retards non justifiés de la période. */
    @Query("""
            SELECT a.eleve.id, SUM(CASE WHEN a.type = com.gestionscolaire.model.enums.TypeAbsence.ABSENCE THEN 1 ELSE 0 END), SUM(CASE WHEN a.type = com.gestionscolaire.model.enums.TypeAbsence.RETARD THEN 1 ELSE 0 END)
            FROM Absence a WHERE a.etablissementId = :etablissementId AND a.eleve IS NOT NULL AND a.date BETWEEN :debut AND :fin
              AND a.statutJustification <> com.gestionscolaire.model.enums.StatutJustification.JUSTIFIE GROUP BY a.eleve.id
            """)
    List<Object[]> compterNonJustifiees(@Param("etablissementId") UUID etablissementId, @Param("debut") LocalDate debut, @Param("fin") LocalDate fin);
}
