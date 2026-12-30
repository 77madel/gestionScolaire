package com.gestionscolaire.repository;

import com.gestionscolaire.model.CandidatureExamen;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CandidatureExamenRepository extends JpaRepository<CandidatureExamen, UUID> {

    @EntityGraph(attributePaths = {"eleve", "classe.niveau", "classe.filiere", "filiere", "salle"})
    @Query("SELECT c FROM CandidatureExamen c WHERE c.session.id = :session ORDER BY c.eleve.nom, c.eleve.prenom, c.eleve.id")
    List<CandidatureExamen> deLaSession(@Param("session") UUID session);

    @EntityGraph(attributePaths = {"session", "classe.niveau", "classe.filiere", "salle"})
    @Query("SELECT c FROM CandidatureExamen c WHERE c.eleve.id = :eleve AND c.session.anneeScolaire.id = :annee")
    List<CandidatureExamen> deLEleve(@Param("eleve") UUID eleve, @Param("annee") UUID annee);

    /** Examens nationaux que cet élève passe cette année. */
    @Query("SELECT c.session.type FROM CandidatureExamen c WHERE c.eleve.id = :eleve AND c.session.anneeScolaire.id = :annee AND c.session.type NOT IN "
            + "(com.gestionscolaire.model.enums.TypeSessionExamen.BLANC, com.gestionscolaire.model.enums.TypeSessionExamen.COMPOSITION)")
    List<TypeSessionExamen> examensNationaux(@Param("eleve") UUID eleve, @Param("annee") UUID annee);

    /** (session, nombre de candidats) */
    @Query("SELECT c.session.id, COUNT(c) FROM CandidatureExamen c WHERE c.etablissementId = :ecole GROUP BY c.session.id")
    List<Object[]> compter(@Param("ecole") UUID ecole);

    /** Salles où des candidats sont placés, dans une autre session. */
    @Query("SELECT DISTINCT c.session.id, c.salle.id FROM CandidatureExamen c WHERE c.etablissementId = :ecole AND c.salle IS NOT NULL AND c.session.id <> :session")
    List<Object[]> sallesDesAutres(@Param("ecole") UUID ecole, @Param("session") UUID session);
}
