package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglageDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageDocumentRepository extends JpaRepository<ReglageDocument, UUID> {
}
