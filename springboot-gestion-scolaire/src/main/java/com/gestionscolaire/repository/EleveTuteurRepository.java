package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface EleveTuteurRepository extends JpaRepository<EleveTuteur, UUID> {

    @Override
    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    Optional<EleveTuteur> findById(UUID id);

    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    List<EleveTuteur> findByEleveIdOrderByTuteurPrincipalDescId(UUID eleveId);

    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    Optional<EleveTuteur> findByEleveIdAndTuteurPrincipalTrue(UUID eleveId);

    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    List<EleveTuteur> findByTuteurUtilisateurId(UUID utilisateurId);

    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    List<EleveTuteur> findByTuteurIdIn(Collection<UUID> tuteurIds);

    boolean existsByEleveIdAndTuteurId(UUID eleveId, UUID tuteurId);

    boolean existsByTuteurId(UUID tuteurId);

    /** (élève, téléphone de l'un de ses responsables) */
    @Query("SELECT l.eleve.id, l.tuteur.telephone FROM EleveTuteur l WHERE l.etablissementId = :etablissementId")
    List<Object[]> telephones(@Param("etablissementId") UUID etablissementId);

    /** Liste de l'établissement courant, avec recherche optionnelle sur le responsable ou l'élève. */
    String FILTRE = " WHERE l.etablissementId = :etablissementId AND (:q IS NULL OR :q = '' "
            + "OR LOWER(CONCAT(t.prenom, ' ', t.nom, ' ', t.prenom)) LIKE LOWER(CONCAT('%', :q, '%')) OR t.telephone LIKE CONCAT('%', :q, '%') "
            + "OR LOWER(CONCAT(e.prenom, ' ', e.nom, ' ', e.prenom)) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(e.matricule) LIKE LOWER(CONCAT('%', :q, '%')))";

    @Query(value = "SELECT l FROM EleveTuteur l JOIN FETCH l.eleve e JOIN FETCH l.tuteur t" + FILTRE,
            countQuery = "SELECT COUNT(l) FROM EleveTuteur l JOIN l.eleve e JOIN l.tuteur t" + FILTRE)
    Page<EleveTuteur> rechercher(@Param("etablissementId") UUID etablissementId, @Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"eleve", "tuteur"})
    List<EleveTuteur> findByEleveIdIn(Collection<UUID> eleveIds);

    /** Parmi ces élèves, ceux qui ont au moins un responsable. */
    @Query("SELECT DISTINCT l.eleve.id FROM EleveTuteur l WHERE l.eleve.id IN :eleves")
    Set<UUID> avecResponsable(@Param("eleves") Collection<UUID> eleves);
}
