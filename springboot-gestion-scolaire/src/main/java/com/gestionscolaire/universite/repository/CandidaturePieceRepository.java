package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CandidaturePiece;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidaturePieceRepository extends JpaRepository<CandidaturePiece, UUID> {

    List<CandidaturePiece> findByCandidatureId(UUID candidatureId);

    Optional<CandidaturePiece> findByCandidatureIdAndPieceId(UUID candidatureId, UUID pieceId);

    boolean existsByPieceId(UUID pieceId);
}
