package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface EvaluationUniversitaireRepository extends JpaRepository<EvaluationUniversitaire, UUID> {

    List<EvaluationUniversitaire> findByAnneeIdOrderByDateAscIntituleAsc(UUID anneeId);

    List<EvaluationUniversitaire> findByAnneeIdAndEcCodeOrderByDateAscIntituleAsc(UUID anneeId, String ecCode);

    List<EvaluationUniversitaire> findByAnneeIdAndEcCodeInOrderByDateAscIntituleAsc(UUID anneeId, java.util.Collection<String> ecCodes);

    /** Une saisie, une transmission et un verrouillage du même EC s'exécutent l'un après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EvaluationUniversitaire e WHERE e.anneeId = :anneeId AND e.ecCode = :ecCode ORDER BY e.id")
    List<EvaluationUniversitaire> verrouiller(UUID anneeId, String ecCode);
}
