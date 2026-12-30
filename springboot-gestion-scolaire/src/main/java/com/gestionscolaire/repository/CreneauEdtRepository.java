package com.gestionscolaire.repository;

import com.gestionscolaire.model.CreneauEdt;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CreneauEdtRepository extends JpaRepository<CreneauEdt, UUID> {

    String PUBLIEE = "v.statut <> com.gestionscolaire.model.enums.StatutEmploiDuTemps.PROJET";

    /** Matière et classe préchargées : un appel ou une absence les lit hors de la transaction. */
    @Override
    @EntityGraph(attributePaths = {"matiere", "classe"})
    Optional<CreneauEdt> findById(UUID id);

    /** Cours de toutes les versions publiées de l'année : sert à compter les cours passés (CreneauxSurPlage). */
    @Query("SELECT c FROM CreneauEdt c JOIN FETCH c.emploiDuTemps v WHERE c.classe.id = :classeId AND c.anneeScolaire.id = :anneeScolaireId AND c.etablissementId = :etablissementId AND " + PUBLIEE)
    List<CreneauEdt> findByClasseIdAndAnneeScolaireIdAndEtablissementId(@Param("classeId") UUID classeId, @Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** Cours de la version appliquée ce jour-là. */
    @Query("SELECT c FROM CreneauEdt c JOIN FETCH c.emploiDuTemps v JOIN FETCH c.classe JOIN FETCH c.matiere JOIN FETCH c.enseignant JOIN FETCH c.salle "
            + "WHERE c.anneeScolaire.id = :anneeScolaireId AND c.etablissementId = :etablissementId AND " + PUBLIEE
            + " AND v.dateEffet <= :jour AND (v.finEffet IS NULL OR v.finEffet >= :jour) ORDER BY c.heureDebut")
    List<CreneauEdt> findEnVigueur(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId, @Param("jour") LocalDate jour);

    /** Premier jour où un emploi du temps publié s'applique cette année. */
    @Query("SELECT MIN(v.dateEffet) FROM EmploiDuTemps v WHERE v.anneeScolaire.id = :anneeScolaireId AND " + PUBLIEE + " AND (v.finEffet IS NULL OR v.finEffet >= v.dateEffet)")
    LocalDate premierJour(@Param("anneeScolaireId") UUID anneeScolaireId);

    @EntityGraph(attributePaths = {"classe", "matiere", "enseignant", "salle"})
    List<CreneauEdt> findByEmploiDuTempsIdOrderByHeureDebut(UUID emploiDuTempsId);

    long countByEmploiDuTempsId(UUID emploiDuTempsId);
}
