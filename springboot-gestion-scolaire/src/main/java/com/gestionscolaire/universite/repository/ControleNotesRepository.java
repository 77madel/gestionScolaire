package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ControleNotes;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ControleNotesRepository extends JpaRepository<ControleNotes, UUID> {

    List<ControleNotes> findByAnneeId(UUID anneeId);

    Optional<ControleNotes> findByAnneeIdAndEcCodeAndSession(UUID anneeId, String ecCode, int session);
}
