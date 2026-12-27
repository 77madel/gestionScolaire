package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageGarant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageGarantRepository extends JpaRepository<ReglageGarant, UUID> {
}
