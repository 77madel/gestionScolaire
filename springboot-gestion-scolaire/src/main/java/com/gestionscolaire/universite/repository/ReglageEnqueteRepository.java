package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageEnquete;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageEnqueteRepository extends JpaRepository<ReglageEnquete, UUID> {
}
