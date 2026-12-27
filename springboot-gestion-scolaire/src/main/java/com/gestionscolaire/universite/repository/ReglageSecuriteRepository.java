package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageSecurite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageSecuriteRepository extends JpaRepository<ReglageSecurite, UUID> {
}
