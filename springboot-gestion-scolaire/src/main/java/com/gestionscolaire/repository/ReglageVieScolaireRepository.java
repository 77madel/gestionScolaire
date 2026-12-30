package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglageVieScolaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageVieScolaireRepository extends JpaRepository<ReglageVieScolaire, UUID> {
}
