package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Versement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VersementRepository extends JpaRepository<Versement, UUID> {

    List<Versement> findByInscriptionIdOrderByDateVersement(UUID inscriptionId);

    List<Versement> findByInscriptionIdInAndMotifAnnulationIsNull(Collection<UUID> inscriptionIds);

    @Query("SELECT MAX(v.numero) FROM Versement v WHERE v.etablissementId = :etablissementId AND v.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
