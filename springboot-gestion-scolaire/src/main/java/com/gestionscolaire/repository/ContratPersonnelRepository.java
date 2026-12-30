package com.gestionscolaire.repository;

import com.gestionscolaire.model.ContratPersonnel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ContratPersonnelRepository extends JpaRepository<ContratPersonnel, UUID> {

    List<ContratPersonnel> findByEnseignantIdOrderByDateDebutDesc(UUID enseignantId);

    @Query("SELECT c FROM ContratPersonnel c JOIN FETCH c.enseignant e WHERE c.etablissementId = :etablissementId AND c.dateFin BETWEEN :du AND :au AND e.statut = com.gestionscolaire.model.enums.StatutCompte.ACTIF "
            + "AND NOT EXISTS (SELECT s FROM ContratPersonnel s WHERE s.enseignant = e AND s.dateDebut > c.dateDebut) ORDER BY c.dateFin")
    List<ContratPersonnel> finissant(@Param("etablissementId") UUID etablissementId, @Param("du") LocalDate du, @Param("au") LocalDate au);
}
