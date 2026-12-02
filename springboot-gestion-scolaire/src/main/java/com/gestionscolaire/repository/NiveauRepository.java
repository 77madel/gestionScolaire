package com.gestionscolaire.repository;

import com.gestionscolaire.model.Niveau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NiveauRepository extends JpaRepository<Niveau, UUID> {

    List<Niveau> findByEtablissementId(UUID etablissementId);

    Optional<Niveau> findByLibelle(String libelle);

    Optional<Niveau> findByOrdre(Integer ordre);

    /** Utile pour proposer automatiquement le niveau supérieur lors du passage (cf. INS-09). */
    Optional<Niveau> findFirstByOrdreGreaterThanOrderByOrdreAsc(Integer ordre);

    Optional<Niveau> findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(Integer ordre, UUID etablissementId);
}
