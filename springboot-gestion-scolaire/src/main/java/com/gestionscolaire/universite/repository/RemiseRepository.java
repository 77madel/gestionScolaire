package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.StatutRemise;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RemiseRepository extends JpaRepository<Remise, UUID> {

    List<Remise> findByInscriptionIdInOrderBySaisieLe(Collection<UUID> inscriptionIds);

    boolean existsByInscriptionId(UUID inscriptionId);

    List<Remise> findByInscriptionIdInAndStatut(Collection<UUID> inscriptionIds, StatutRemise statut);

    @Query("SELECT r FROM Remise r, InscriptionUniversitaire i WHERE i.id = r.inscriptionId AND i.anneeId = :anneeId ORDER BY r.saisieLe DESC")
    List<Remise> parAnnee(UUID anneeId);
}
