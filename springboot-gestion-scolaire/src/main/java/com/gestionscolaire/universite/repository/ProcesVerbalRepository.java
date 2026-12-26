package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ProcesVerbal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProcesVerbalRepository extends JpaRepository<ProcesVerbal, UUID> {

    List<ProcesVerbal> findByJuryIdOrderByVersionDesc(UUID juryId);

    /** Publications échues dont les étudiants ne sont pas encore prévenus, tous établissements confondus. */
    @Query("SELECT p FROM ProcesVerbal p WHERE p.enVigueur = true AND p.prevenus = false AND p.publicationLe <= :maintenant")
    List<ProcesVerbal> aAnnoncer(LocalDateTime maintenant);

    @Query("SELECT MAX(p.numero) FROM ProcesVerbal p WHERE p.etablissementId = :etablissementId AND p.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
