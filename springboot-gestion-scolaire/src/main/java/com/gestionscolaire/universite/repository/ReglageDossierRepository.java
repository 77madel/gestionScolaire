package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageDossier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageDossierRepository extends JpaRepository<ReglageDossier, UUID> {
}
