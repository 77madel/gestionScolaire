package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ModificationIdentite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ModificationIdentiteRepository extends JpaRepository<ModificationIdentite, UUID> {

    List<ModificationIdentite> findByEleveIdOrderByModifieLeDesc(UUID eleveId);
}
