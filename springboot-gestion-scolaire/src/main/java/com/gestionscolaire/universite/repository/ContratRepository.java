package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Contrat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContratRepository extends JpaRepository<Contrat, UUID> {

    List<Contrat> findByEtablissementIdOrderByDebutDesc(UUID etablissementId);

    List<Contrat> findByEnseignantIdOrderByDebutDesc(UUID enseignantId);

    List<Contrat> findByEtablissementIdAndAlerteLeIsNullAndArreteLeIsNullAndFinBetween(UUID etablissementId, LocalDate debut, LocalDate fin);

    @Query("SELECT MAX(x.numero) FROM Contrat x WHERE x.etablissementId = :etablissementId AND x.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
