package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.StatutMemoire;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemoireRepository extends JpaRepository<Memoire, UUID> {

    List<Memoire> findByEtablissementIdOrderByProposeLeDesc(UUID etablissementId);

    List<Memoire> findByInscriptionIdInOrderByProposeLeDesc(Collection<UUID> inscriptionIds);

    List<Memoire> findByDirecteurId(UUID directeurId);

    @Query("SELECT m FROM Memoire m, InscriptionUniversitaire i WHERE i.id = m.inscriptionId AND i.anneeId = :anneeId ORDER BY m.proposeLe DESC")
    List<Memoire> parAnnee(UUID anneeId);

    /** Étudiants d'une année confiés à des directeurs. */
    @Query("SELECT m FROM Memoire m, InscriptionUniversitaire i WHERE i.id = m.inscriptionId AND i.anneeId = :anneeId AND m.directeurId IS NOT NULL AND m.statut <> :refuse")
    List<Memoire> encadres(UUID anneeId, StatutMemoire refuse);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT x FROM Memoire x WHERE x.id = :id")
    Optional<Memoire> verrouiller(UUID id);
}
