package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Equivalence;
import com.gestionscolaire.universite.model.NatureEquivalence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EquivalenceRepository extends JpaRepository<Equivalence, UUID> {

    List<Equivalence> findByInscriptionIdInOrderByDecideeLeAscSaisieLeAsc(Collection<UUID> inscriptionIds);

    boolean existsByInscriptionIdAndNature(UUID inscriptionId, NatureEquivalence nature);
}
