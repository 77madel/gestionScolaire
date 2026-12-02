package com.gestionscolaire.repository;

import com.gestionscolaire.model.Cours;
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
public interface CoursRepository extends JpaRepository<Cours, UUID> {

    @Override
    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    Optional<Cours> findById(UUID id);

    /** Espace élève : cours de la classe de l'élève pour l'année active, avec recherche optionnelle. */
    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    @Query(value = "SELECT c FROM Cours c WHERE c.classe.id = :classeId AND c.anneeScolaire.id = :anneeScolaireId "
            + "AND c.actif = true AND (:q IS NULL OR :q = '' "
            + "OR LOWER(c.titre) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.matiere.libelle) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.enseignant.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.enseignant.prenom) LIKE LOWER(CONCAT('%', :q, '%')))",
            countQuery = "SELECT COUNT(c) FROM Cours c WHERE c.classe.id = :classeId AND c.anneeScolaire.id = :anneeScolaireId "
            + "AND c.actif = true AND (:q IS NULL OR :q = '' "
            + "OR LOWER(c.titre) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.matiere.libelle) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.enseignant.nom) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(c.enseignant.prenom) LIKE LOWER(CONCAT('%', :q, '%')))")
    Page<Cours> findDisponiblesPourClasse(@Param("classeId") UUID classeId,
                                           @Param("anneeScolaireId") UUID anneeScolaireId,
                                           @Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    List<Cours> findByEnseignantIdOrderByDateCreationDesc(UUID enseignantId);

    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    List<Cours> findByEnseignantIdAndEtablissementIdOrderByDateCreationDesc(UUID enseignantId, UUID etablissementId);
}
