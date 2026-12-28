package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Seance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeanceRepository extends JpaRepository<Seance, UUID> {

    List<Seance> findByAnneeIdAndDebutBetweenOrderByDebutAsc(UUID anneeId, LocalDateTime debut, LocalDateTime fin);

    List<Seance> findByEnseignantIdAndDebutBetweenOrderByDebutAsc(UUID enseignantId, LocalDateTime debut, LocalDateTime fin);

    List<Seance> findByEtablissementIdAndDebutBetweenOrderByDebutAsc(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);

    /** Séances publiées et maintenues d'un cours, dans l'ordre. */
    List<Seance> findByAnneeIdAndEcIdInAndPublieeTrueAndOccupeTrueOrderByDebutAsc(UUID anneeId, Collection<UUID> ecIds);

    /** Séances de l'année déjà terminées, publiées et maintenues. */
    List<Seance> findByAnneeIdAndPublieeTrueAndOccupeTrueAndFinLessThanEqualOrderByDebutAsc(UUID anneeId, LocalDateTime maintenant);

    List<Seance> findByOrigineIdIn(Collection<UUID> origineIds);

    /** La séance et celles de sa série qui suivent, dans l'ordre. */
    List<Seance> findBySerieIdAndDebutGreaterThanEqualOrderByDebutAsc(UUID serieId, LocalDateTime debut);

    /** Séances de l'établissement qui occupent quelqu'un pendant ce créneau. */
    @Query("""
            SELECT s FROM Seance s WHERE s.etablissementId = :etablissementId AND s.occupe = true
              AND s.debut < :fin AND s.fin > :debut ORDER BY s.debut
            """)
    List<Seance> chevauchant(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);

    /** Verrouille la séance le temps de la transaction : deux appels simultanés s'enregistrent l'un après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Seance s WHERE s.id = :id")
    Optional<Seance> verrouiller(UUID id);
}
