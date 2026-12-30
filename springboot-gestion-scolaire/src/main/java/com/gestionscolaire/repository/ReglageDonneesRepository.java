package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglageDonnees;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageDonneesRepository extends JpaRepository<ReglageDonnees, UUID> {
}
