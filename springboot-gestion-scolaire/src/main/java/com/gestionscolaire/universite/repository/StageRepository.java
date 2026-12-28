package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Stage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StageRepository extends JpaRepository<Stage, UUID> {

    @Query("SELECT s FROM Stage s, InscriptionUniversitaire i WHERE i.id = s.inscriptionId AND i.anneeId = :anneeId ORDER BY s.creeLe DESC")
    List<Stage> parAnnee(UUID anneeId);

    List<Stage> findByInscriptionIdInOrderByDebutDesc(Collection<UUID> inscriptionIds);

    int countByEntrepriseIdAndAnnuleLeIsNull(UUID entrepriseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Stage s WHERE s.id = :id")
    Optional<Stage> verrouiller(UUID id);

    @Query("SELECT MAX(x.numero) FROM Stage x WHERE x.etablissementId = :etablissementId AND x.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
