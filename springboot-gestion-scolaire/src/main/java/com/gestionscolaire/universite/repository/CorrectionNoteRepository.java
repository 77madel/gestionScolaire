package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CorrectionNote;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CorrectionNoteRepository extends JpaRepository<CorrectionNote, UUID> {

    List<CorrectionNote> findByEtablissementIdOrderByDemandeeLeDesc(UUID etablissementId);

    List<CorrectionNote> findByEvaluationIdOrderByDemandeeLeDesc(UUID evaluationId);

    /** Une demande n'est décidée qu'une fois. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CorrectionNote c WHERE c.id = :id")
    Optional<CorrectionNote> verrouiller(UUID id);
}
