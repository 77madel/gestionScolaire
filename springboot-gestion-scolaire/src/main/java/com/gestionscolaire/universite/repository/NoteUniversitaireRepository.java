package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.NoteUniversitaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface NoteUniversitaireRepository extends JpaRepository<NoteUniversitaire, UUID> {

    List<NoteUniversitaire> findByEvaluationIdIn(Collection<UUID> evaluationIds);

    List<NoteUniversitaire> findByEvaluationIdInAndInscriptionIdIn(Collection<UUID> evaluationIds, Collection<UUID> inscriptionIds);

    boolean existsByEvaluationId(UUID evaluationId);
}
