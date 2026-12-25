package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Reinscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ReinscriptionRepository extends JpaRepository<Reinscription, UUID> {

    List<Reinscription> findByAnneeId(UUID anneeId);

    List<Reinscription> findByEleveId(UUID eleveId);

    /** 1 pour le premier appel, 0 ensuite : un double appui n'inscrit pas deux fois. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Reinscription r SET r.confirmeeLe = :maintenant WHERE r.id = :id AND r.confirmeeLe IS NULL")
    int marquerConfirmee(UUID id, LocalDateTime maintenant);
}
