package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Syllabus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SyllabusRepository extends JpaRepository<Syllabus, UUID> {
}
