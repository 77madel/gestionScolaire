package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageCours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageCoursRepository extends JpaRepository<ReglageCours, UUID> {
}
