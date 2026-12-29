package com.gestionscolaire.repository;

import com.gestionscolaire.model.EmploiDuTemps;
import com.gestionscolaire.model.enums.StatutEmploiDuTemps;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmploiDuTempsRepository extends JpaRepository<EmploiDuTemps, UUID> {

    @EntityGraph(attributePaths = {"publiePar"})
    List<EmploiDuTemps> findByAnneeScolaireIdAndEtablissementIdOrderByVersionDesc(UUID anneeScolaireId, UUID etablissementId);

    Optional<EmploiDuTemps> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutEmploiDuTemps statut);
}
