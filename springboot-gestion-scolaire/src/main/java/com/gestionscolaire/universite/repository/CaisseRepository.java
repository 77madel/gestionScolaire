package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Caisse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CaisseRepository extends JpaRepository<Caisse, UUID> {

    /** La plus ancienne d'abord : une caisse oubliée la veille se ferme avant d'en ouvrir une autre. */
    Optional<Caisse> findFirstByCaissierIdAndFermeeLeIsNullOrderByJour(UUID caissierId);

    boolean existsByCaissierIdAndJour(UUID caissierId, LocalDate jour);

    List<Caisse> findByEtablissementIdAndJourBetweenOrderByJourDescOuverteLeDesc(UUID etablissementId, LocalDate debut, LocalDate fin);
}
