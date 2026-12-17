package com.gestionscolaire.repository;

import com.gestionscolaire.dto.RepartitionCategorieDepenseDto;
import com.gestionscolaire.model.Depense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DepenseRepository extends JpaRepository<Depense, UUID> {

    List<Depense> findByAnneeScolaireIdAndEtablissementIdOrderByDateDepenseDesc(UUID anneeScolaireId, UUID etablissementId);

    /** Total des dépenses de l'année, ventilé par catégorie - cf. StatistiqueDepenseDto. */
    @Query("SELECT new com.gestionscolaire.dto.RepartitionCategorieDepenseDto(d.categorie, COALESCE(SUM(d.montant), 0)) "
            + "FROM Depense d WHERE d.anneeScolaire.id = :anneeScolaireId AND d.etablissementId = :etablissementId GROUP BY d.categorie")
    List<RepartitionCategorieDepenseDto> sommerParCategorie(
            @Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);
}
