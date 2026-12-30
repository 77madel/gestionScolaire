package com.gestionscolaire.repository;

import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InscriptionRepository extends JpaRepository<Inscription, UUID> {

    /**
     * Charge éleve/classe/année scolaire en même temps que l'inscription : évite les
     * LazyInitializationException quand l'entité est ensuite utilisée par un autre service
     * transactionnel (ex. génération de la carte élève juste après validation, où la session
     * d'origine est déjà fermée - open-in-view=false).
     */
    @Override
    @EntityGraph(attributePaths = {"eleve", "classe", "anneeScolaire"})
    Optional<Inscription> findById(UUID id);

    /** Un élève n'a qu'une inscription par année scolaire ; un dossier refusé ne compte pas et peut être suivi d'un autre. */
    @Query("SELECT i FROM Inscription i WHERE i.eleve.id = :eleveId AND i.anneeScolaire.id = :anneeScolaireId "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE")
    Optional<Inscription> findByEleveIdAndAnneeScolaireId(@Param("eleveId") UUID eleveId, @Param("anneeScolaireId") UUID anneeScolaireId);

    default boolean existsByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId) {
        return findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId).isPresent();
    }

    /** Sert à détecter un redoublement sans aucun historique d'inscription (cf. règle de gestion INS-05). */
    boolean existsByEleveId(UUID eleveId);

    /** Verrou du profil d'établissement : une seule inscription suffit à le figer. */
    boolean existsByEtablissementId(UUID etablissementId);

    List<Inscription> findByClasseId(UUID classeId);

    /** Élèves admis dans la classe : dossier validé, ou accepté à titre provisoire. */
    @Query("SELECT i FROM Inscription i WHERE i.classe.id = :classeId AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, "
            + "com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)")
    List<Inscription> findAdmis(@Param("classeId") UUID classeId);

    @Query("SELECT i FROM Inscription i WHERE i.classe.id = :classeId AND i.etablissementId = :etablissementId AND i.statut IN "
            + "(com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)")
    List<Inscription> findAdmis(@Param("classeId") UUID classeId, @Param("etablissementId") UUID etablissementId);

    /** Sert à répartir automatiquement les réinscriptions entre les classes d'un même niveau. */
    long countByClasseId(UUID classeId);

    /** Effectif "actif" d'une classe : exclut les élèves marqués sortis (cf. règle de gestion). */
    @Query("SELECT COUNT(i) FROM Inscription i WHERE i.classe.id = :classeId AND i.eleve.statutScolarite <> :statutScolarite "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE")
    long countByClasseIdAndEleveStatutScolariteNot(@Param("classeId") UUID classeId, @Param("statutScolarite") StatutScolarite statutScolarite);

    Page<Inscription> findByClasseId(UUID classeId, Pageable pageable);

    List<Inscription> findByClasseIdAndEtablissementId(UUID classeId, UUID etablissementId);

    Page<Inscription> findByClasseIdAndEtablissementId(UUID classeId, UUID etablissementId, Pageable pageable);

    @Query("SELECT i FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, "
            + "com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)")
    List<Inscription> findAdmisDeLAnnee(@Param("anneeScolaireId") UUID anneeScolaireId);

    /** Élèves admis cette année, avec ce qu'il faut pour calculer leurs comptes. */
    @EntityGraph(attributePaths = {"eleve", "classe.niveau", "classe.filiere", "anneeScolaire"})
    @Query("SELECT i FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId AND i.etablissementId = :etablissementId AND i.statut IN "
            + "(com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) ORDER BY i.eleve.nom, i.eleve.prenom")
    List<Inscription> findComptes(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    @Query("SELECT i FROM Inscription i JOIN FETCH i.eleve e JOIN FETCH i.classe c JOIN FETCH c.niveau WHERE i.anneeScolaire.id = :anneeScolaireId AND i.etablissementId = :etablissementId "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE ORDER BY e.nom, e.prenom")
    List<Inscription> nonRefusees(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** Élèves présents dans ces classes, par ordre alphabétique. */
    @Query("SELECT i FROM Inscription i JOIN FETCH i.eleve e JOIN FETCH i.classe c WHERE c.id IN :classes AND e.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE ORDER BY e.nom, e.prenom")
    List<Inscription> pourLesNotes(@Param("classes") java.util.Collection<UUID> classes);

    @EntityGraph(attributePaths = {"classe"})
    List<Inscription> findByEleveIdIn(java.util.Collection<UUID> eleveIds);

    List<Inscription> findByEleveIdOrderByAnneeScolaireIdDesc(UUID eleveId);

    Page<Inscription> findByEleveId(UUID eleveId, Pageable pageable);

    /** Comme findByClasseIdAndEtablissementId, mais exclut les élèves sortis et les dossiers refusés - sert à l'appel et aux cartes élèves. */
    @Query("SELECT i FROM Inscription i WHERE i.classe.id = :classeId AND i.etablissementId = :etablissementId "
            + "AND i.eleve.statutScolarite <> :statutScolarite AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE")
    Page<Inscription> findByClasseIdAndEtablissementIdAndEleveStatutScolariteNot(
            @Param("classeId") UUID classeId, @Param("etablissementId") UUID etablissementId,
            @Param("statutScolarite") StatutScolarite statutScolarite, Pageable pageable);

    /** Effectif d'une classe : élèves admis, sans les élèves sortis - cf. STA-01. */
    @Query("SELECT COUNT(i) FROM Inscription i WHERE i.classe.id = :classeId AND i.eleve.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)")
    long countAdmis(@Param("classeId") UUID classeId);

    /** (classe, nombre d'élèves admis et présents) */
    @Query("SELECT i.classe.id, COUNT(i) FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId AND i.etablissementId = :etablissementId "
            + "AND i.eleve.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) GROUP BY i.classe.id")
    List<Object[]> compterParClasse(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** (classe, élèves admis et présents, dont filles, dossiers pas encore admis) */
    @Query("SELECT i.classe.id, SUM(CASE WHEN i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) THEN 1 ELSE 0 END), "
            + "SUM(CASE WHEN i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) AND i.eleve.sexe = com.gestionscolaire.model.enums.Sexe.F THEN 1 ELSE 0 END), "
            + "SUM(CASE WHEN i.statut IN (com.gestionscolaire.model.enums.StatutDossier.EN_ATTENTE, com.gestionscolaire.model.enums.StatutDossier.INCOMPLET, com.gestionscolaire.model.enums.StatutDossier.A_CORRIGER) THEN 1 ELSE 0 END) "
            + "FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId AND i.etablissementId = :etablissementId "
            + "AND i.eleve.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI GROUP BY i.classe.id")
    List<Object[]> compterEffectifs(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** Classes où un élève a été admis ou est arrivé d'une autre classe depuis ce moment. */
    @Query("SELECT DISTINCT i.classe.id FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId AND (i.decideLe >= :depuis "
            + "OR EXISTS (SELECT c FROM ChangementClasse c WHERE c.inscription = i AND c.enregistreLe >= :depuis))")
    List<UUID> classesAvecArrivees(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("depuis") java.time.LocalDateTime depuis);

    /** Comptes des élèves de ces classes et de leurs responsables, avec leur classe. */
    @Query("SELECT DISTINCT u, i.classe.nom FROM Inscription i JOIN Utilisateur u ON (u = i.eleve.utilisateur OR u IN (SELECT l.tuteur.utilisateur FROM EleveTuteur l WHERE l.eleve = i.eleve)) "
            + "WHERE i.classe.id IN :classeIds AND i.eleve.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI AND u.statutActif = TRUE "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)")
    List<Object[]> comptesDesFamilles(@Param("classeIds") java.util.Collection<UUID> classeIds);

    /**
     * Liste des inscriptions de l'année scolaire active, filtrable par classe, niveau et statut
     * de scolarité de l'élève - sert à l'export PDF/Excel de la liste des élèves inscrits.
     */
    @Query("SELECT i FROM Inscription i "
            + "JOIN FETCH i.eleve "
            + "JOIN FETCH i.classe c "
            + "JOIN FETCH c.niveau "
            + "WHERE i.anneeScolaire.id = :anneeScolaireId "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE "
            + "AND (:classeId IS NULL OR i.classe.id = :classeId) "
            + "AND (:niveauId IS NULL OR i.classe.niveau.id = :niveauId) "
            + "AND (:statut IS NULL OR i.eleve.statutScolarite = :statut) "
            + "AND (:sexe IS NULL OR i.eleve.sexe = :sexe) "
            + "AND (:dossier IS NULL OR i.statut = :dossier) "
            + "ORDER BY i.eleve.nom, i.eleve.prenom")
    List<Inscription> rechercherPourExport(@Param("anneeScolaireId") UUID anneeScolaireId,
                                            @Param("classeId") UUID classeId,
                                            @Param("niveauId") UUID niveauId,
                                            @Param("statut") StatutScolarite statut,
                                            @Param("sexe") com.gestionscolaire.model.enums.Sexe sexe,
                                            @Param("dossier") StatutDossier dossier);

    /** Toutes les inscriptions de l'école dans l'un de ces états, les plus anciennes d'abord. */
    @EntityGraph(attributePaths = {"eleve", "classe", "classe.niveau", "anneeScolaire", "saisiPar"})
    @Query("SELECT i FROM Inscription i WHERE i.etablissementId = :etablissementId AND i.statut IN :statuts AND (:classeId IS NULL OR i.classe.id = :classeId) "
            + "ORDER BY i.soumisLe, i.id")
    Page<Inscription> parStatut(@Param("etablissementId") UUID etablissementId, @Param("statuts") java.util.Collection<StatutDossier> statuts,
                                @Param("classeId") UUID classeId, Pageable pageable);

    /** Inscriptions saisies par cette personne, les dernières d'abord. */
    @EntityGraph(attributePaths = {"eleve", "classe"})
    List<Inscription> findBySaisiParIdAndStatutInOrderBySoumisLeDescIdDesc(UUID saisiParId, java.util.Collection<StatutDossier> statuts);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutDossier statut);

    long countByEtablissementIdAndStatutAndProvisoireJusquAuBefore(UUID etablissementId, StatutDossier statut, java.time.LocalDate jour);

    List<Inscription> findByEtablissementIdAndStatutAndRappelValidationLeIsNullAndSoumisLeBefore(UUID etablissementId, StatutDossier statut, java.time.LocalDateTime limite);

    /** (année, élèves admis, dont filles), avec ceux partis depuis. */
    @Query("SELECT i.anneeScolaire.id, COUNT(i), SUM(CASE WHEN i.eleve.sexe = com.gestionscolaire.model.enums.Sexe.F THEN 1 ELSE 0 END) FROM Inscription i WHERE i.etablissementId = :ecole "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) GROUP BY i.anneeScolaire.id")
    List<Object[]> compterParAnnee(@Param("ecole") UUID ecole);
}
