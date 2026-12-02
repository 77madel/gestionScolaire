package com.gestionscolaire.repository;

import com.gestionscolaire.model.Support;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SupportRepository extends JpaRepository<Support, UUID> {

    @Override
    @EntityGraph(attributePaths = {"chapitre", "chapitre.cours", "chapitre.cours.enseignant"})
    Optional<Support> findById(UUID id);

    List<Support> findByChapitreIdOrderByOrdre(UUID chapitreId);

    List<Support> findByChapitreIdAndEtablissementIdOrderByOrdre(UUID chapitreId, UUID etablissementId);

    /** Tous les supports des chapitres d'un cours (chargés en une requête pour éviter le N+1 lors de l'assemblage de l'arbre). */
    List<Support> findByChapitre_CoursIdOrderByOrdre(UUID coursId);

    long countByChapitre_CoursId(UUID coursId);
}
