package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageVacation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageVacationRepository extends JpaRepository<ReglageVacation, UUID> {
}
