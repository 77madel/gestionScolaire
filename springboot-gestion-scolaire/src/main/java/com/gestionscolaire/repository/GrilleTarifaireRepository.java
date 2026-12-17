package com.gestionscolaire.repository;

import com.gestionscolaire.model.GrilleTarifaire;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GrilleTarifaireRepository extends JpaRepository<GrilleTarifaire, UUID> {

    /** Même raison que findByAnneeScolaireIdAndEtablissementId ci-dessous : niveau doit être chargé avec l'entité. */
    @EntityGraph(attributePaths = "niveau")
    @Override
    Optional<GrilleTarifaire> findById(UUID id);

    /** Tarif par défaut de tout le niveau (aucune classe spécifique ne le surcharge). */
    Optional<GrilleTarifaire> findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(UUID niveauId, UUID anneeScolaireId);

    /** Surcharge valable uniquement pour cette classe précise - cf. GrilleTarifaire. */
    Optional<GrilleTarifaire> findByClasseIdAndAnneeScolaireId(UUID classeId, UUID anneeScolaireId);

    /**
     * JOIN FETCH obligatoire : open-in-view est désactivé (cf. application.yml), donc le niveau et
     * la classe (chargés paresseusement) ne peuvent plus être lus par le contrôleur une fois la
     * transaction de ce service terminée - cf. GrilleTarifaireController.toDto.
     */
    @Query("SELECT g FROM GrilleTarifaire g JOIN FETCH g.niveau LEFT JOIN FETCH g.classe WHERE g.anneeScolaire.id = :anneeScolaireId AND g.etablissementId = :etablissementId")
    List<GrilleTarifaire> findByAnneeScolaireIdAndEtablissementId(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);
}
