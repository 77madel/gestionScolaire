package com.gestionscolaire.repository;

import com.gestionscolaire.model.AffectationEnseignant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AffectationEnseignantRepository extends JpaRepository<AffectationEnseignant, UUID> {

    /** Classe/matière/enseignant chargés en même temps : évite les LazyInitializationException. */
    @Override
    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant"})
    Optional<AffectationEnseignant> findById(UUID id);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant"})
    List<AffectationEnseignant> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);

    /** Classe/matière chargées en même temps : évite les LazyInitializationException pour la fiche de charge - cf. CLS-08. */
    @EntityGraph(attributePaths = {"classe", "matiere"})
    List<AffectationEnseignant> findByEnseignantIdAndAnneeScolaireId(UUID enseignantId, UUID anneeScolaireId);

    List<AffectationEnseignant> findByClasseIdAndAnneeScolaireId(UUID classeId, UUID anneeScolaireId);

    List<AffectationEnseignant> findByEnseignantIdAndClasseIdAndAnneeScolaireId(
            UUID enseignantId, UUID classeId, UUID anneeScolaireId);

    /** Vérifie qu'un enseignant est bien affecté à une classe/matière donnée - cf. NOT-01. */
    List<AffectationEnseignant> findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(
            UUID enseignantId, UUID classeId, UUID matiereId, UUID anneeScolaireId);

    /** Toutes les affectations (tous enseignants confondus) d'une classe/matière - sert à plafonner le volume horaire total. */
    List<AffectationEnseignant> findByClasseIdAndMatiereIdAndAnneeScolaireId(
            UUID classeId, UUID matiereId, UUID anneeScolaireId);

    @EntityGraph(attributePaths = {"classe", "matiere"})
    List<AffectationEnseignant> findByEnseignantIdAndAnneeScolaireIdAndEtablissementId(
            UUID enseignantId, UUID anneeScolaireId, UUID etablissementId);

    List<AffectationEnseignant> findByClasseIdAndAnneeScolaireIdAndEtablissementId(
            UUID classeId, UUID anneeScolaireId, UUID etablissementId);
}
