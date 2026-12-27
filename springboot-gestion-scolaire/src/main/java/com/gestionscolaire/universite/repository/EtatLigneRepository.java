package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EtatLigne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EtatLigneRepository extends JpaRepository<EtatLigne, UUID> {

    List<EtatLigne> findByEtatIdIn(Collection<UUID> etatIds);

    List<EtatLigne> findByContratIdAndActiveTrue(UUID contratId);

    List<EtatLigne> findBySeanceIdInAndActiveTrue(Collection<UUID> seanceIds);

    boolean existsByContratId(UUID contratId);

    boolean existsBySeanceIdAndActiveTrue(UUID seanceId);

    /** Heures d'un contrat déjà mises en paiement, en minutes. */
    @Query("SELECT COALESCE(SUM(l.payees), 0) FROM EtatLigne l WHERE l.contratId = :contratId AND l.active = true")
    long minutesPayees(UUID contratId);
}
