package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ExamenPlace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExamenPlaceRepository extends JpaRepository<ExamenPlace, UUID> {

    List<ExamenPlace> findByEvaluationIdIn(Collection<UUID> evaluationIds);

    List<ExamenPlace> findByInscriptionIdIn(Collection<UUID> inscriptionIds);
}
