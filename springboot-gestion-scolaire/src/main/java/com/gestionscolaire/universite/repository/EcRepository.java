package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Ec;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface EcRepository extends JpaRepository<Ec, UUID> {

    List<Ec> findByMaquetteIdOrderByCodeAsc(UUID maquetteId);

    /** EC portant ce code : dans cette maquette, ou dans une autre formation de l'établissement (EF-STR-07). */
    @Query("""
            SELECT x.id FROM Ec x JOIN Maquette m ON m.id = x.maquetteId
            WHERE x.etablissementId = :etablissementId AND UPPER(x.code) = UPPER(:code)
              AND (m.id = :maquetteId OR m.formationId <> :formationId)
            """)
    List<UUID> idsUtilisantLeCode(UUID etablissementId, UUID formationId, UUID maquetteId, String code);

    List<Ec> findByUeIdInOrderByCodeAsc(java.util.Collection<UUID> ueIds);

    List<Ec> findByUeId(UUID ueId);

    /** Le même EC dans toutes les versions de sa maquette. */
    List<Ec> findByEtablissementIdAndCodeIgnoreCase(UUID etablissementId, String code);
}
