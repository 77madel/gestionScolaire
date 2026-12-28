package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageDemande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageDemandeRepository extends JpaRepository<ReglageDemande, UUID> {
}
