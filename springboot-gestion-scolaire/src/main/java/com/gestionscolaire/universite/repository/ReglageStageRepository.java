package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageStage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageStageRepository extends JpaRepository<ReglageStage, UUID> {
}
