package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.EtatCivil;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EtatCivilRepository extends JpaRepository<EtatCivil, UUID> {
}
