package com.gestionscolaire.repository;

import com.gestionscolaire.model.VoeuOrientation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface VoeuOrientationRepository extends JpaRepository<VoeuOrientation, UUID> {

    @EntityGraph(attributePaths = {"filiere", "inscription"})
    List<VoeuOrientation> findByInscriptionIdInOrderByRang(Collection<UUID> inscriptions);

    /** (élève, filière) des vœux approuvés pour l'année de ces décisions, le préféré d'abord. */
    @Query("SELECT v.inscription.eleve.id, v.filiere.id FROM VoeuOrientation v, DecisionFinAnnee d WHERE d.id IN :decisions AND v.etablissementId = :ecole AND v.inscription.eleve = d.eleve AND v.inscription.anneeScolaire = d.anneeScolaire "
            + "AND v.avis = com.gestionscolaire.model.enums.AvisOrientation.FAVORABLE ORDER BY v.rang")
    List<Object[]> favorables(@Param("ecole") UUID ecole, @Param("decisions") Collection<UUID> decisions);
}
