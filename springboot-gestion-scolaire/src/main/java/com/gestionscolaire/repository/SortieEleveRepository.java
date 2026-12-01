package com.gestionscolaire.repository;

import com.gestionscolaire.model.SortieEleve;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SortieEleveRepository extends JpaRepository<SortieEleve, UUID> {

    Optional<SortieEleve> findByEleveId(UUID eleveId);
}
