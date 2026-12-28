package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DepotDevoir;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepotDevoirRepository extends JpaRepository<DepotDevoir, UUID> {

    List<DepotDevoir> findByDevoirIdIn(Collection<UUID> devoirIds);

    boolean existsByDevoirId(UUID devoirId);

    Optional<DepotDevoir> findByDevoirIdAndInscriptionId(UUID devoirId, UUID inscriptionId);

    @Query("SELECT MAX(x.numero) FROM DepotDevoir x WHERE x.etablissementId = :etablissementId AND x.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
