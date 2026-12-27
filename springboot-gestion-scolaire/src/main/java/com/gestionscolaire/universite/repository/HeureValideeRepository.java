package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.HeureValidee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HeureValideeRepository extends JpaRepository<HeureValidee, UUID> {

    List<HeureValidee> findByAnneeId(UUID anneeId);
}
