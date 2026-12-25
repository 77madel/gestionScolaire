package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Seance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SeanceRepository extends JpaRepository<Seance, UUID> {

    List<Seance> findByAnneeIdAndDebutBetweenOrderByDebutAsc(UUID anneeId, LocalDateTime debut, LocalDateTime fin);

    List<Seance> findByEnseignantIdAndDebutBetweenOrderByDebutAsc(UUID enseignantId, LocalDateTime debut, LocalDateTime fin);

    List<Seance> findByOrigineIdIn(Collection<UUID> origineIds);

    /** La séance et celles de sa série qui suivent, dans l'ordre. */
    List<Seance> findBySerieIdAndDebutGreaterThanEqualOrderByDebutAsc(UUID serieId, LocalDateTime debut);

    /** Séances de l'établissement qui occupent quelqu'un pendant ce créneau. */
    @Query("""
            SELECT s FROM Seance s WHERE s.etablissementId = :etablissementId AND s.occupe = true
              AND s.debut < :fin AND s.fin > :debut ORDER BY s.debut
            """)
    List<Seance> chevauchant(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);
}
