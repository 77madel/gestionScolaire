package com.gestionscolaire.repository;

import com.gestionscolaire.dto.SommeParAnneeDto;
import com.gestionscolaire.dto.SommeParTypeDto;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutPaiement;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaiementScolariteRepository extends JpaRepository<PaiementScolarite, UUID> {

    /**
     * Charge l'élève et l'année scolaire avec le paiement : évite la LazyInitializationException
     * quand le contrôleur génère le reçu PDF après la fin de la transaction du service
     * (open-in-view=false) - cause du "Téléchargement impossible" du reçu.
     */
    @Override
    @EntityGraph(attributePaths = {"eleve", "anneeScolaire", "encaissePar", "annulationDemandeePar", "annulePar"})
    Optional<PaiementScolarite> findById(UUID id);

    /** Y compris les paiements annulés, qui restent affichés mais ne comptent plus. */
    @EntityGraph(attributePaths = {"encaissePar"})
    List<PaiementScolarite> findByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId);

    /** Ce que cette personne a encaissé ce jour-là, y compris ce qui a été annulé depuis. */
    @EntityGraph(attributePaths = {"eleve"})
    List<PaiementScolarite> findByEncaisseParIdAndDatePaiementOrderByNumeroRecuDesc(UUID encaisseParId, java.time.LocalDate jour);

    List<PaiementScolarite> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutPaiement statut);

    Optional<PaiementScolarite> findByNumeroRecu(String numeroRecu);

    /**
     * Requêtes natives délibérées : @SQLRestriction("supprime = false") sur PaiementScolarite ne
     * s'applique qu'aux requêtes JPQL/dérivées, jamais au SQL natif. Des équivalents dérivés
     * (count/exists simples) ignoreraient les paiements soft-supprimés et feraient réattribuer par
     * genererNumeroRecu() un numéro de reçu déjà utilisé par un paiement supprimé
     * (cf. EleveRepository.findSupprimes pour l'explication complète du contournement).
     */
    @Query(value = "SELECT COUNT(*) FROM paiement_scolarite WHERE etablissement_id = :etablissementId", nativeQuery = true)
    long countByEtablissementIdIncludingDeleted(@Param("etablissementId") UUID etablissementId);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM paiement_scolarite WHERE numero_recu = :numeroRecu AND etablissement_id = :etablissementId)", nativeQuery = true)
    boolean existsByNumeroRecuAndEtablissementIdIncludingDeleted(
            @Param("numeroRecu") String numeroRecu, @Param("etablissementId") UUID etablissementId);

    /** Chiffre d'affaires de l'année, ventilé par type de paiement - cf. StatistiqueFinanciereDto. */
    @Query("SELECT new com.gestionscolaire.dto.SommeParTypeDto(p.type, COALESCE(SUM(p.montant), 0)) "
            + "FROM PaiementScolarite p WHERE p.anneeScolaire.id = :anneeScolaireId AND p.etablissementId = :etablissementId AND p.annuleLe IS NULL GROUP BY p.type")
    List<SommeParTypeDto> sommerParType(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** Total reçu, toutes années confondues - pour la comparaison avec les années précédentes. */
    @Query("SELECT new com.gestionscolaire.dto.SommeParAnneeDto(p.anneeScolaire.id, COALESCE(SUM(p.montant), 0)) "
            + "FROM PaiementScolarite p WHERE p.etablissementId = :etablissementId AND p.annuleLe IS NULL GROUP BY p.anneeScolaire.id")
    List<SommeParAnneeDto> sommerParAnnee(@Param("etablissementId") UUID etablissementId);

    /** Requête native délibérée - cf. EleveRepository.findSupprimes pour l'explication complète. */
    @Query(value = "SELECT * FROM paiement_scolarite WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<PaiementScolarite> findSupprimes(@Param("etablissementId") UUID etablissementId);

    @Modifying
    @Query(value = "UPDATE paiement_scolarite SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);
}
