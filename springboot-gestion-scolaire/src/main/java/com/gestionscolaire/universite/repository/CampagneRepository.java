package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Campagne;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampagneRepository extends JpaRepository<Campagne, UUID> {

    List<Campagne> findByAnneeIdOrderByDebutDesc(UUID anneeId);

    boolean existsByAnneeIdAndFormationIdAndNiveau(UUID anneeId, UUID formationId, int niveau);

    List<Campagne> findByEtablissementIdAndEnLigneTrueAndDebutLessThanEqualAndFinGreaterThanEqual(
            UUID etablissementId, LocalDate debutAuPlusTard, LocalDate finAuPlusTot);

    boolean existsByAnneeId(UUID anneeId);

    boolean existsByFormationId(UUID formationId);

    /** Verrouille la campagne le temps de la transaction : deux agents ne prennent pas la même place. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT x FROM Campagne x WHERE x.id = :id")
    Optional<Campagne> verrouiller(UUID id);
}
