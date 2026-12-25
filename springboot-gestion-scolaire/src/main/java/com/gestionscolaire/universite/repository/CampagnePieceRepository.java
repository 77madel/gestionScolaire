package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CampagnePiece;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CampagnePieceRepository extends JpaRepository<CampagnePiece, UUID> {

    List<CampagnePiece> findByCampagneIdOrderByIntitule(UUID campagneId);
}
