package com.gestionscolaire.repository;

import com.gestionscolaire.model.IncidentDonnees;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentDonneesRepository extends JpaRepository<IncidentDonnees, UUID> {

    @EntityGraph(attributePaths = "enregistrePar")
    List<IncidentDonnees> findByEtablissementIdOrderByDetecteLeDescEnregistreLeDesc(UUID etablissementId);

    Optional<IncidentDonnees> findByIdAndEtablissementId(UUID id, UUID etablissementId);
}
