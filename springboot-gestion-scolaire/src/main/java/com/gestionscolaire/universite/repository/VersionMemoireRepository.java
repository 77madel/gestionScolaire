package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.VersionMemoire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VersionMemoireRepository extends JpaRepository<VersionMemoire, UUID> {

    List<VersionMemoire> findByMemoireIdOrderByNumeroDesc(UUID memoireId);
}
