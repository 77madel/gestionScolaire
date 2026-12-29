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

    List<Inscription> findByClasseIdAndStatut(UUID classeId, StatutDossier statut);

    List<Inscription> findByClasseIdAndStatutAndEtablissementId(UUID classeId, StatutDossier statut, UUID etablissementId);

    /** Sert à répartir automatiquement les réinscriptions entre les classes d'un même niveau. */
    long countByClasseId(UUID classeId);

    /** Effectif "actif" d'une classe : exclut les élèves marqués sortis (cf. règle de gestion). */
    @Query("SELECT COUNT(i) FROM Inscription i WHERE i.classe.id = :classeId AND i.eleve.statutScolarite <> :statutScolarite "
            + "AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE")
    long countByClasseIdAndEleveStatutScolariteNot(@Param("classeId") UUID classeId, @Param("statutScolarite") StatutScolarite statutScolarite);

    Page<Inscription> findByClasseId(UUID classeId, Pageable pageable);

    List<Inscription> findByClasseIdAndEtablissementId(UUID classeId, UUID etablissementId);

    Page<Inscription> findByClasseIdAndEtablissementId(UUID classeId, UUID etablissementId, Pageable pageable);

    List<Inscription> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutDossier statut);

    List<Inscription> findByEleveIdOrderByAnneeScolaireIdDesc(UUID eleveId);

    Page<Inscription> findByEleveId(UUID eleveId, Pageable pageable);

    /** Comme findByClasseIdAndEtablissementId, mais exclut les élèves sortis et les dossiers refusés - sert à l'appel et aux cartes élèves. */
    @Query("SELECT i FROM Inscription i WHERE i.classe.id = :classeId AND i.etablissementId = :etablissementId "
            + "AND i.eleve.statutScolarite <> :statutScolarite AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE")
    Page<Inscription> findByClasseIdAndEtablissementIdAndEleveStatutScolariteNot(
            @Param("classeId") UUID classeId, @Param("etablissementId") UUID etablissementId,
            @Param("statutScolarite") StatutScolarite statutScolarite, Pageable pageable);

    /** Effectif "actif" validé d'une classe : exclut les élèves marqués sortis - cf. STA-01. */
    long countByClasseIdAndStatutAndEleveStatutScolariteNot(UUID classeId, StatutDossier statut, StatutScolarite statutScolarite);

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
            + "ORDER BY i.eleve.nom, i.eleve.prenom")
    List<Inscription> rechercherPourExport(@Param("anneeScolaireId") UUID anneeScolaireId,
                                            @Param("classeId") UUID classeId,
                                            @Param("niveauId") UUID niveauId,
                                            @Param("statut") StatutScolarite statut);
}
