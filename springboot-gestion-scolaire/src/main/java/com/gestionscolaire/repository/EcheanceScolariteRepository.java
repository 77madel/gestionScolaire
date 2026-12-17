package com.gestionscolaire.repository;

import com.gestionscolaire.model.EcheanceScolarite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EcheanceScolariteRepository extends JpaRepository<EcheanceScolarite, UUID> {

    /** Échéancier par défaut de tout le niveau (aucune classe spécifique ne le remplace). */
    List<EcheanceScolarite> findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(UUID niveauId, UUID anneeScolaireId);

    /** Échéancier propre à cette classe précise, qui remplace entièrement celui du niveau. */
    List<EcheanceScolarite> findByClasseIdAndAnneeScolaireIdOrderByDateEcheanceAsc(UUID classeId, UUID anneeScolaireId);

    /**
     * JOIN FETCH obligatoire : open-in-view est désactivé (cf. application.yml), donc le niveau et
     * la classe (chargés paresseusement) ne peuvent plus être lus par le contrôleur une fois la
     * transaction de ce service terminée - cf. EcheanceScolariteController.toDto.
     */
    @Query("SELECT e FROM EcheanceScolarite e JOIN FETCH e.niveau LEFT JOIN FETCH e.classe WHERE e.anneeScolaire.id = :anneeScolaireId AND e.etablissementId = :etablissementId ORDER BY e.dateEcheance ASC")
    List<EcheanceScolarite> findByAnneeScolaireIdAndEtablissementIdOrderByDateEcheanceAsc(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);
}
