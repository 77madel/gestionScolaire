package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Pret;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PretRepository extends JpaRepository<Pret, UUID> {

    List<Pret> findByEtablissementIdAndRenduLeIsNullOrderByEcheance(UUID etablissementId);

    List<Pret> findByExemplaireIdInAndRenduLeIsNull(Collection<UUID> exemplaireIds);

    @Query("SELECT p FROM Pret p WHERE (p.eleveId = :lecteurId OR p.enseignantId = :lecteurId) AND p.renduLe IS NULL ORDER BY p.echeance")
    List<Pret> ouverts(UUID lecteurId);

    @Query("SELECT p FROM Pret p WHERE (p.eleveId = :lecteurId OR p.enseignantId = :lecteurId) AND p.renduLe IS NOT NULL ORDER BY p.renduLe DESC")
    List<Pret> rendus(UUID lecteurId, Limit limite);
}
