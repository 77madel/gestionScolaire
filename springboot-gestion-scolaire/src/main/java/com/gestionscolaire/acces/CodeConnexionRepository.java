package com.gestionscolaire.acces;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CodeConnexionRepository extends JpaRepository<CodeConnexion, UUID> {

    long countByTelephoneAndCreeLeAfter(String telephone, LocalDateTime date);

    long countByAdresseAndCreeLeAfter(String adresse, LocalDateTime date);

    /** Un essai à la fois : deux requêtes simultanées ne trompent pas le compteur. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CodeConnexion> findFirstByTelephoneOrderByCreeLeDesc(String telephone);

    /** Comptes de parents ouverts par ce numéro : c'est celui de la fiche du parent qui compte, toujours à jour. */
    @Query(value = "SELECT DISTINCT u.id FROM utilisateur u JOIN tuteur t ON t.utilisateur_id = u.id "
            + "WHERE RIGHT(REGEXP_REPLACE(t.telephone, '\\D', '', 'g'), 8) = :telephone AND u.role = 'PARENT' AND u.statut_actif AND NOT u.supprime", nativeQuery = true)
    List<UUID> comptes(String telephone);

    @Modifying
    @Query("DELETE FROM CodeConnexion c WHERE c.creeLe < :limite")
    int effacerAvant(LocalDateTime limite);
}
