package com.gestionscolaire.repository;

import com.gestionscolaire.model.PieceJustificative;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, UUID> {

    List<PieceJustificative> findByInscriptionIdOrderByDateAjoutDesc(UUID inscriptionId);

    /** Une pièce déposée une année sert encore les années suivantes (INS-04). */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "inscription")
    List<PieceJustificative> findByInscriptionEleveIdIn(java.util.Collection<UUID> eleveIds);
}
