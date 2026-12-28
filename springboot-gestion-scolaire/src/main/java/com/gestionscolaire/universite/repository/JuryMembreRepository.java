package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.JuryMembre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JuryMembreRepository extends JpaRepository<JuryMembre, UUID> {

    List<JuryMembre> findByJuryId(UUID juryId);
}
