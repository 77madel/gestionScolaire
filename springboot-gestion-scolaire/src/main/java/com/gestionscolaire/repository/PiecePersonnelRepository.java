package com.gestionscolaire.repository;

import com.gestionscolaire.model.PiecePersonnel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PiecePersonnelRepository extends JpaRepository<PiecePersonnel, UUID> {

    List<PiecePersonnel> findByEnseignantIdOrderByLibelle(UUID enseignantId);

    @Query("SELECT p FROM PiecePersonnel p JOIN FETCH p.enseignant e WHERE p.etablissementId = :etablissementId AND p.expireLe BETWEEN :du AND :au AND e.statut = com.gestionscolaire.model.enums.StatutCompte.ACTIF ORDER BY p.expireLe")
    List<PiecePersonnel> expirant(@Param("etablissementId") UUID etablissementId, @Param("du") LocalDate du, @Param("au") LocalDate au);
}
