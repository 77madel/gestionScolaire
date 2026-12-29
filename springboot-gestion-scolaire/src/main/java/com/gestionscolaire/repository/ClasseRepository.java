package com.gestionscolaire.repository;

import com.gestionscolaire.model.Classe;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ClasseRepository extends JpaRepository<Classe, UUID> {

    List<Classe> findByAnneeScolaireId(UUID anneeScolaireId);

    Page<Classe> findByAnneeScolaireId(UUID anneeScolaireId, Pageable pageable);

    List<Classe> findByNiveauIdAndAnneeScolaireId(UUID niveauId, UUID anneeScolaireId);

    List<Classe> findByProfesseurPrincipalId(UUID enseignantId);

    /** Avec ce qu'il faut pour composer l'emploi du temps. */
    @EntityGraph(attributePaths = {"niveau", "filiere", "salle"})
    @Query("SELECT c FROM Classe c WHERE c.anneeScolaire.id = :anneeScolaireId AND c.etablissementId = :etablissementId ORDER BY c.niveau.ordre, c.nom")
    List<Classe> findCompletes(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    List<Classe> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);

    Page<Classe> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId, Pageable pageable);

    List<Classe> findByNiveauIdAndAnneeScolaireIdAndEtablissementId(UUID niveauId, UUID anneeScolaireId, UUID etablissementId);
}
