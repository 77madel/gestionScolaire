package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageStatistique;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageStatistiqueRepository extends JpaRepository<ReglageStatistique, UUID> {
}
