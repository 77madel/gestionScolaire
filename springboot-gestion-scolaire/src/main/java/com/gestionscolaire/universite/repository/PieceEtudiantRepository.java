package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.PieceEtudiant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PieceEtudiantRepository extends JpaRepository<PieceEtudiant, UUID> {

    List<PieceEtudiant> findByEleveIdOrderByDeposeeLeDesc(UUID eleveId);

    /** Pièces en usage dont la validité finit au plus tard ce jour-là. */
    List<PieceEtudiant> findByEtablissementIdAndRemplaceeLeIsNullAndValableJusquAuLessThanEqualOrderByValableJusquAu(UUID etablissementId, LocalDate jour);

    @Query("SELECT COUNT(m) > 0 FROM ModificationIdentite m WHERE m.pieceId = :id")
    boolean prouveUneModification(UUID id);
}
