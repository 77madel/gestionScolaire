package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutInscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InscriptionUniversitaireRepository extends JpaRepository<InscriptionUniversitaire, UUID> {

    List<InscriptionUniversitaire> findByAnneeIdOrderByDateInscriptionDesc(UUID anneeId);

    List<InscriptionUniversitaire> findByAnneeIdAndStatut(UUID anneeId, StatutInscription statut);

    List<InscriptionUniversitaire> findByEleveId(UUID eleveId);

    List<InscriptionUniversitaire> findByEleveIdIn(Collection<UUID> eleveIds);

    List<InscriptionUniversitaire> findByImportId(UUID importId);

    List<InscriptionUniversitaire> findByAnneeIdAndFormationIdAndNiveauAndStatut(
            UUID anneeId, UUID formationId, int niveau, StatutInscription statut);

    boolean existsByAnneeIdAndFormationIdAndNiveauAndStatutTarif(UUID anneeId, UUID formationId, int niveau, String statutTarif);

    boolean existsByCandidatureIdAndStatutNot(UUID candidatureId, StatutInscription statut);

    List<InscriptionUniversitaire> findByEtablissementIdAndStatut(UUID etablissementId, StatutInscription statut);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutInscription statut);

    /** Verrouille l'inscription le temps de la transaction : deux versements simultanés ne dépassent pas le montant dû. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT x FROM InscriptionUniversitaire x WHERE x.id = :id")
    Optional<InscriptionUniversitaire> verrouiller(UUID id);
}
