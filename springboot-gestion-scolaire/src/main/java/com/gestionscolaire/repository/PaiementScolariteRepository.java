package com.gestionscolaire.repository;

import com.gestionscolaire.dto.SommeParAnneeDto;
import com.gestionscolaire.dto.SommeParTypeDto;
import com.gestionscolaire.model.PaiementScolarite;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
    @EntityGraph(attributePaths = {"eleve", "anneeScolaire", "encaissePar", "annulationDemandeePar", "annulePar", "remboursementPar", "priseEnCharge", "caisse", "imputations"})
    Optional<PaiementScolarite> findById(UUID id);

    /** Y compris les paiements annulés, qui restent affichés mais ne comptent plus. */
    @EntityGraph(attributePaths = {"encaissePar", "priseEnCharge", "imputations"})
    List<PaiementScolarite> findByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId);

    /** Ce que cette personne a encaissé ce jour-là, y compris ce qui a été annulé depuis. */
    @EntityGraph(attributePaths = {"eleve", "imputations"})
    List<PaiementScolarite> findByEncaisseParIdAndDatePaiementOrderByNumeroRecuDesc(UUID encaisseParId, java.time.LocalDate jour);

    @EntityGraph(attributePaths = {"priseEnCharge", "imputations"})
    List<PaiementScolarite> findByAnneeScolaireIdAndEtablissementId(UUID anneeScolaireId, UUID etablissementId);

    @EntityGraph(attributePaths = {"eleve", "imputations"})
    List<PaiementScolarite> findByCaisseIdInOrderByNumeroRecu(java.util.Collection<UUID> caisseIds);

    /** Argent entré, annulé ou rendu dans la période, pour le journal comptable. */
    @EntityGraph(attributePaths = {"eleve", "anneeScolaire", "encaissePar", "priseEnCharge", "imputations"})
    @Query("SELECT p FROM PaiementScolarite p WHERE p.etablissementId = :etablissementId AND (p.datePaiement BETWEEN :debut AND :fin "
            + "OR p.annuleLe BETWEEN :debutHeure AND :finHeure OR p.remboursementLe BETWEEN :debutHeure AND :finHeure) ORDER BY p.datePaiement, p.numeroRecu")
    List<PaiementScolarite> ecritures(@Param("etablissementId") UUID etablissementId, @Param("debut") java.time.LocalDate debut, @Param("fin") java.time.LocalDate fin,
                                      @Param("debutHeure") java.time.LocalDateTime debutHeure, @Param("finHeure") java.time.LocalDateTime finHeure);

    /** Reçus dont le numéro finit ainsi, les plus récents d'abord. */
    @EntityGraph(attributePaths = {"eleve", "encaissePar", "priseEnCharge", "imputations"})
    List<PaiementScolarite> findByEtablissementIdAndNumeroRecuEndingWithIgnoreCaseOrderByDatePaiementDesc(UUID etablissementId, String finDuNumero);

    @EntityGraph(attributePaths = {"eleve", "encaissePar", "annulationDemandeePar", "priseEnCharge", "imputations"})
    List<PaiementScolarite> findByEtablissementIdAndAnnulationDemandeeLeIsNotNullAndAnnuleLeIsNullOrderByAnnulationDemandeeLe(UUID etablissementId);

    /** Payés pour une inscription refusée que rien n'a remplacée ; la direction n'a pas encore dit ce qu'elle en fait (règle 26). */
    @EntityGraph(attributePaths = {"eleve", "encaissePar", "priseEnCharge", "imputations"})
    @Query("SELECT p FROM PaiementScolarite p WHERE p.etablissementId = :etablissementId AND p.annuleLe IS NULL AND p.remboursement IS NULL "
            + "AND EXISTS (SELECT 1 FROM Inscription i WHERE i.eleve = p.eleve AND i.anneeScolaire = p.anneeScolaire AND i.statut = com.gestionscolaire.model.enums.StatutDossier.REJETE) "
            + "AND NOT EXISTS (SELECT 1 FROM Inscription i WHERE i.eleve = p.eleve AND i.anneeScolaire = p.anneeScolaire AND i.statut <> com.gestionscolaire.model.enums.StatutDossier.REJETE) "
            + "ORDER BY p.datePaiement")
    List<PaiementScolarite> aRembourser(@Param("etablissementId") UUID etablissementId);

    boolean existsByPriseEnChargeIdAndAnnuleLeIsNull(UUID priseEnChargeId);

    @Query("SELECT p.numeroRecu FROM PaiementScolarite p WHERE p.etablissementId = :etablissementId AND p.mode = :mode AND UPPER(p.reference) = UPPER(:reference) AND p.annuleLe IS NULL")
    List<String> recusAvecReference(@Param("etablissementId") UUID etablissementId, @Param("mode") com.gestionscolaire.model.enums.ModePaiement mode, @Param("reference") String reference);

    @EntityGraph(attributePaths = {"eleve", "imputations"})
    Optional<PaiementScolarite> findByCodeVerification(String codeVerification);

    /** Réserve le numéro suivant. L'école est verrouillée jusqu'à la fin : deux paiements ne se croisent jamais, et un échec rend le numéro. */
    @Query(value = "INSERT INTO compteur_recu (etablissement_id, dernier) VALUES (:etablissementId, 1) "
            + "ON CONFLICT (etablissement_id) DO UPDATE SET dernier = compteur_recu.dernier + 1 RETURNING dernier", nativeQuery = true)
    long numeroSuivant(@Param("etablissementId") UUID etablissementId);

    /** Même verrou, sans prendre de numéro : le reçu en a déjà un, dans la série d'un appareil. */
    @Query(value = "INSERT INTO compteur_recu (etablissement_id, dernier) VALUES (:etablissementId, 0) "
            + "ON CONFLICT (etablissement_id) DO UPDATE SET dernier = compteur_recu.dernier RETURNING dernier", nativeQuery = true)
    long verrouillerCompteur(@Param("etablissementId") UUID etablissementId);

    /** Chiffre d'affaires de l'année, ventilé par type de paiement - cf. StatistiqueFinanciereDto. */
    @Query("SELECT new com.gestionscolaire.dto.SommeParTypeDto(KEY(i), SUM(VALUE(i))) "
            + "FROM PaiementScolarite p JOIN p.imputations i WHERE p.anneeScolaire.id = :anneeScolaireId AND p.etablissementId = :etablissementId AND p.annuleLe IS NULL AND (p.remboursement IS NULL OR p.remboursement <> com.gestionscolaire.model.enums.Remboursement.RENDU) GROUP BY KEY(i)")
    List<SommeParTypeDto> sommerParType(@Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId);

    /** Total reçu, toutes années confondues - pour la comparaison avec les années précédentes. */
    @Query("SELECT new com.gestionscolaire.dto.SommeParAnneeDto(p.anneeScolaire.id, COALESCE(SUM(p.montant), 0)) "
            + "FROM PaiementScolarite p WHERE p.etablissementId = :etablissementId AND p.annuleLe IS NULL "
            + "AND (p.remboursement IS NULL OR p.remboursement <> com.gestionscolaire.model.enums.Remboursement.RENDU) GROUP BY p.anneeScolaire.id")
    List<SommeParAnneeDto> sommerParAnnee(@Param("etablissementId") UUID etablissementId);

    /** Argent reçu entre ces dates, sans ce qui a été annulé ou rendu. */
    @Query("SELECT COALESCE(SUM(p.montant), 0) FROM PaiementScolarite p WHERE p.etablissementId = :ecole AND p.datePaiement BETWEEN :du AND :au AND p.annuleLe IS NULL "
            + "AND (p.remboursement IS NULL OR p.remboursement <> com.gestionscolaire.model.enums.Remboursement.RENDU)")
    java.math.BigDecimal recu(@Param("ecole") UUID ecole, @Param("du") java.time.LocalDate du, @Param("au") java.time.LocalDate au);
}
