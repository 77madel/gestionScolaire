package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DoubleCorrection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DoubleCorrectionRepository extends JpaRepository<DoubleCorrection, UUID> {

    List<DoubleCorrection> findByCorrecteurId(UUID correcteurId);
}
