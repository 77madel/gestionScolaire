package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Releve;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReleveRepository extends JpaRepository<Releve, UUID> {

    Optional<Releve> findByCode(String code);

    List<Releve> findByInscriptionIdIn(Collection<UUID> inscriptionIds);

    @Query("SELECT MAX(r.numero) FROM Releve r WHERE r.etablissementId = :etablissementId AND r.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
