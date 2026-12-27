package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EquivalenceUe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EquivalenceUeRepository extends JpaRepository<EquivalenceUe, UUID> {

    List<EquivalenceUe> findByEquivalenceIdInOrderBySemestreAscCodeAsc(Collection<UUID> equivalenceIds);
}
