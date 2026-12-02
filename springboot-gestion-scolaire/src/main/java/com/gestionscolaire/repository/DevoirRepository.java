package com.gestionscolaire.repository;

import com.gestionscolaire.model.Devoir;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DevoirRepository extends JpaRepository<Devoir, UUID> {

    @Override
    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    Optional<Devoir> findById(UUID id);

    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    List<Devoir> findByEnseignantIdOrderByDateCreationDesc(UUID enseignantId);

    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    List<Devoir> findByEnseignantIdAndEtablissementIdOrderByDateCreationDesc(UUID enseignantId, UUID etablissementId);

    /** Espace élève : devoirs de la classe de l'élève pour l'année active. */
    @EntityGraph(attributePaths = {"matiere", "classe", "enseignant", "anneeScolaire"})
    List<Devoir> findByClasseIdAndAnneeScolaireIdOrderByDateCreationDesc(UUID classeId, UUID anneeScolaireId);
}
