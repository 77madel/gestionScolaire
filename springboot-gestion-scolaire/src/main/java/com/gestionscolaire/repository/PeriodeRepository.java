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
}
