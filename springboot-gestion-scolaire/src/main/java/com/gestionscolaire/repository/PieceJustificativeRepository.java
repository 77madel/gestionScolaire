package com.gestionscolaire.repository;

import com.gestionscolaire.model.PieceJustificative;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, UUID> {

    List<PieceJustificative> findByInscriptionIdOrderByDateAjoutDesc(UUID inscriptionId);
}
