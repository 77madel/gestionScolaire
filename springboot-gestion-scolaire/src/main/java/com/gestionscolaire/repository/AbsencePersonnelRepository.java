package com.gestionscolaire.repository;

import com.gestionscolaire.model.AbsencePersonnel;
import com.gestionscolaire.model.enums.StatutAbsencePersonnel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AbsencePersonnelRepository extends JpaRepository<AbsencePersonnel, UUID> {

    /** Absences qui touchent ces jours. */
    @Query("SELECT a FROM AbsencePersonnel a JOIN FETCH a.enseignant WHERE a.etablissementId = :etablissementId AND a.dateDebut <= :au AND a.dateFin >= :du ORDER BY a.dateDebut DESC")
    List<AbsencePersonnel> entre(@Param("etablissementId") UUID etablissementId, @Param("du") LocalDate du, @Param("au") LocalDate au);

    List<AbsencePersonnel> findByEnseignantIdOrderByDateDebutDesc(UUID enseignantId);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutAbsencePersonnel statut);
}
