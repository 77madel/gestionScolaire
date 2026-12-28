package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Coordonnees;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CoordonneesRepository extends JpaRepository<Coordonnees, UUID> {
}
