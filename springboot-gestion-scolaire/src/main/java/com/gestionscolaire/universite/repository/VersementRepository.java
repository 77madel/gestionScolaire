package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.Versement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VersementRepository extends JpaRepository<Versement, UUID> {

    List<Versement> findByInscriptionIdOrderByDateVersement(UUID inscriptionId);

    List<Versement> findByInscriptionIdIn(Collection<UUID> inscriptionIds);

    boolean existsByInscriptionId(UUID inscriptionId);

    List<Versement> findByCaisseIdInOrderByDateVersement(Collection<UUID> caisseIds);

    List<Versement> findByEtablissementIdAndDateVersementBetweenOrderByDateVersementAscNumeroAsc(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);

    Optional<Versement> findByCode(String code);

    boolean existsByOrigineId(UUID origineId);

    /** Paiements reçus par ces moyens et qui comptent encore (RG-FIN-08). */
    @Query("SELECT v FROM Versement v WHERE v.etablissementId = :etablissementId AND v.type = com.gestionscolaire.universite.model.TypeOperation.VERSEMENT "
            + "AND v.mode IN :modes AND NOT EXISTS (SELECT a FROM Versement a WHERE a.origineId = v.id)")
    List<Versement> recus(UUID etablissementId, Collection<ModeVersement> modes);

    @Query("SELECT MAX(v.numero) FROM Versement v WHERE v.etablissementId = :etablissementId AND v.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
