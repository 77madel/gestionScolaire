package com.gestionscolaire.repository;

import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutPaiement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaiementScolariteRepository extends JpaRepository<PaiementScolarite, UUID> {

    List<PaiementScolarite> findByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId);

    List<PaiementScolarite> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutPaiement statut);

    Optional<PaiementScolarite> findByNumeroRecu(String numeroRecu);

    boolean existsByNumeroRecuAndEtablissementId(String numeroRecu, UUID etablissementId);

    long countByEtablissementId(UUID etablissementId);

    /** Total tous établissements confondus - cf. StatistiquePlateformeServiceImpl. */
    @Query("SELECT COALESCE(SUM(p.montant), 0) FROM PaiementScolarite p")
    BigDecimal sommeMontantsPourPlateforme();

    /** Requête native délibérée - cf. EleveRepository.findSupprimes pour l'explication complète. */
    @Query(value = "SELECT * FROM paiement_scolarite WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<PaiementScolarite> findSupprimes(@Param("etablissementId") UUID etablissementId);

    @Modifying
    @Query(value = "UPDATE paiement_scolarite SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);
}
