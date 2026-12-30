package com.gestionscolaire.repository;

import com.gestionscolaire.model.NoteExamen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NoteExamenRepository extends JpaRepository<NoteExamen, UUID> {

    List<NoteExamen> findByEpreuveId(UUID epreuveId);

    List<NoteExamen> findByEpreuveSessionId(UUID sessionId);

    boolean existsByEpreuveSessionId(UUID sessionId);
}
