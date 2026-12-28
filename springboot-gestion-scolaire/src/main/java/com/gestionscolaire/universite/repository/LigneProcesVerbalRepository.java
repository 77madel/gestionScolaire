package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.LigneProcesVerbal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LigneProcesVerbalRepository extends JpaRepository<LigneProcesVerbal, UUID> {

    List<LigneProcesVerbal> findByPvId(UUID pvId);

    /** Lignes des PV en vigueur de ces étudiants. */
    @Query("SELECT l FROM LigneProcesVerbal l WHERE l.eleveId IN :eleveIds AND l.pvId IN (SELECT p.id FROM ProcesVerbal p WHERE p.enVigueur = true)")
    List<LigneProcesVerbal> enVigueur(Collection<UUID> eleveIds);
}
