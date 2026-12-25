package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.TypeGroupe;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface GroupeRepository extends JpaRepository<Groupe, UUID> {

    List<Groupe> findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(UUID anneeId);

    boolean existsByFormationId(UUID formationId);

    boolean existsByAnneeIdAndFormationIdAndSemestreAndTypeAndCodeIgnoreCase(
            UUID anneeId, UUID formationId, int semestre, TypeGroupe type, String code);

    /** Verrouille les groupes d'un même enseignement : deux affectations simultanées ne dépassent pas l'effectif. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT g FROM Groupe g WHERE g.anneeId = :anneeId AND g.formationId = :formationId
              AND g.semestre = :semestre AND g.type = :type ORDER BY g.code
            """)
    List<Groupe> verrouillerEnseignement(UUID anneeId, UUID formationId, int semestre, TypeGroupe type);
}
