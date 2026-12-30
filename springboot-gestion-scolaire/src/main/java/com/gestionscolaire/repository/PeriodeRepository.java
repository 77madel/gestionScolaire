package com.gestionscolaire.repository;

import com.gestionscolaire.model.Periode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PeriodeRepository extends JpaRepository<Periode, UUID> {

    List<Periode> findByAnneeScolaireIdOrderByDateDebutAsc(UUID anneeScolaireId);

    /** Période dont le bulletin sert de base à la proposition automatique de fin d'année - cf. INS-09. */
    Optional<Periode> findByAnneeScolaireIdAndPeriodeFinaleTrue(UUID anneeScolaireId);

    /** 1 si ce rappel n'était pas encore parti. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "INSERT INTO relance_notes (periode_id, date_limite, jours) VALUES (:periode, :limite, :jours) ON CONFLICT DO NOTHING", nativeQuery = true)
    int noterRelance(@org.springframework.data.repository.query.Param("periode") UUID periode, @org.springframework.data.repository.query.Param("limite") java.time.LocalDate limite,
                     @org.springframework.data.repository.query.Param("jours") int jours);
}
