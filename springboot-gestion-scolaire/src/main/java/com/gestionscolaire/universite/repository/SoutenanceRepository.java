package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Soutenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SoutenanceRepository extends JpaRepository<Soutenance, UUID> {

    /** Soutenances de l'établissement qui ont lieu pendant ce créneau. */
    @Query("SELECT s FROM Soutenance s WHERE s.etablissementId = :etablissementId AND s.debut < :fin AND s.fin > :debut ORDER BY s.debut")
    List<Soutenance> chevauchant(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);

    /** Étudiants dont la note de cette épreuve vient d'un jury de soutenance. */
    @Query("SELECT m.inscriptionId FROM Soutenance s, Memoire m WHERE m.id = s.memoireId AND s.evaluationId = :evaluationId")
    List<UUID> inscriptionsNotees(UUID evaluationId);

    @Query("SELECT s FROM Soutenance s, Memoire m WHERE m.id = s.memoireId AND s.evaluationId = :evaluationId AND m.inscriptionId = :inscriptionId")
    Optional<Soutenance> notee(UUID evaluationId, UUID inscriptionId);

    @Query("SELECT MAX(x.numero) FROM Soutenance x WHERE x.etablissementId = :etablissementId AND x.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
