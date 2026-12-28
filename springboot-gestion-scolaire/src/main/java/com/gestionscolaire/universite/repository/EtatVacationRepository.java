package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EtatVacation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EtatVacationRepository extends JpaRepository<EtatVacation, UUID> {

    List<EtatVacation> findByAnneeIdOrderByNumeroDesc(UUID anneeId);

    List<EtatVacation> findByEnseignantIdAndAnneeIdOrderByNumeroDesc(UUID enseignantId, UUID anneeId);

    @Query("SELECT MAX(x.numero) FROM EtatVacation x WHERE x.etablissementId = :etablissementId AND x.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
