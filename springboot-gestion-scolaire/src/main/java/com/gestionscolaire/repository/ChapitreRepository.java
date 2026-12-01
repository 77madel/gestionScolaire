package com.gestionscolaire.repository;

import com.gestionscolaire.model.Chapitre;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChapitreRepository extends JpaRepository<Chapitre, UUID> {

    @Override
    @EntityGraph(attributePaths = {"cours", "cours.enseignant", "chapitreParent"})
    Optional<Chapitre> findById(UUID id);

    /** Tous les chapitres (racines + sous-chapitres) d'un cours, triés par ordre - assemblés en arbre côté service. */
    List<Chapitre> findByCoursIdOrderByOrdre(UUID coursId);
}
