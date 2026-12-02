package com.gestionscolaire.repository;

import com.gestionscolaire.model.Tuteur;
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
public interface TuteurRepository extends JpaRepository<Tuteur, UUID> {

    @EntityGraph(attributePaths = "eleve")
    List<Tuteur> findByEleveId(UUID eleveId);

    @EntityGraph(attributePaths = "eleve")
    Optional<Tuteur> findByEleveIdAndTuteurPrincipalTrue(UUID eleveId);

    @EntityGraph(attributePaths = "eleve")
    List<Tuteur> findByUtilisateurId(UUID utilisateurId);

    boolean existsByEleveIdAndUtilisateurId(UUID eleveId, UUID utilisateurId);

    /** Liste de l'établissement courant, avec recherche optionnelle sur le tuteur ou l'élève rattaché. */
    @Query(value = "SELECT t FROM Tuteur t JOIN FETCH t.eleve e WHERE t.etablissementId = :etablissementId AND (:q IS NULL OR :q = '' "
            + "OR LOWER(t.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(t.prenom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.matricule) LIKE LOWER(CONCAT('%', :q, '%')))",
            countQuery = "SELECT COUNT(t) FROM Tuteur t JOIN t.eleve e WHERE t.etablissementId = :etablissementId AND (:q IS NULL OR :q = '' "
            + "OR LOWER(t.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(t.prenom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(e.matricule) LIKE LOWER(CONCAT('%', :q, '%')))")
    Page<Tuteur> rechercher(@Param("etablissementId") UUID etablissementId, @Param("q") String q, Pageable pageable);
}
