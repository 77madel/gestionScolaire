package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Maquette;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MaquetteRepository extends JpaRepository<Maquette, UUID> {

    List<Maquette> findByEtablissementIdOrderByVersionDesc(UUID etablissementId);

    List<Maquette> findByFormationIdOrderByVersionDesc(UUID formationId);

    boolean existsByFormationId(UUID formationId);

    /** Verrouille la maquette le temps de la transaction : rien ne s'y ajoute pendant sa validation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Maquette m WHERE m.id = :id")
    Optional<Maquette> verrouiller(UUID id);
}
