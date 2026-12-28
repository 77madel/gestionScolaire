package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Ue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface UeRepository extends JpaRepository<Ue, UUID> {

    List<Ue> findByMaquetteIdOrderBySemestreAscCodeAsc(UUID maquetteId);

    List<Ue> findByMaquetteIdInAndSemestreOrderByCodeAsc(java.util.Collection<UUID> maquetteIds, int semestre);

    /** UE portant ce code : dans cette maquette, ou dans une autre formation de l'établissement (EF-STR-07). */
    @Query("""
            SELECT x.id FROM Ue x JOIN Maquette m ON m.id = x.maquetteId
            WHERE x.etablissementId = :etablissementId AND UPPER(x.code) = UPPER(:code)
              AND (m.id = :maquetteId OR m.formationId <> :formationId)
            """)
    List<UUID> idsUtilisantLeCode(UUID etablissementId, UUID formationId, UUID maquetteId, String code);
}
