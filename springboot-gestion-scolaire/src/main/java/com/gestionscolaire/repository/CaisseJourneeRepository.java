package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface CaisseJourneeRepository extends JpaRepository<CaisseJournee, UUID> {

    /** Une caisse ne change pas pendant qu'un paiement y entre ou qu'on la compte. */
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CaisseJournee c WHERE c.id = :id")
    Optional<CaisseJournee> verrouiller(@Param("id") UUID id);

    Optional<CaisseJournee> findByCaissierIdAndJour(UUID caissierId, LocalDate jour);

    @EntityGraph(attributePaths = {"caissier", "valideePar"})
    List<CaisseJournee> findByCaissierIdAndJourGreaterThanEqualOrderByJourDesc(UUID caissierId, LocalDate depuis);

    @EntityGraph(attributePaths = {"caissier", "valideePar"})
    List<CaisseJournee> findByCaissierIdAndStatutAndJourBeforeOrderByJour(UUID caissierId, StatutCaisse statut, LocalDate jour);

    @EntityGraph(attributePaths = {"caissier", "valideePar"})
    List<CaisseJournee> findByEtablissementIdAndJourBetweenOrderByJourDesc(UUID etablissementId, LocalDate debut, LocalDate fin);

    @EntityGraph(attributePaths = {"caissier", "valideePar"})
    List<CaisseJournee> findByEtablissementIdAndStatutOrderByJour(UUID etablissementId, StatutCaisse statut);
}
