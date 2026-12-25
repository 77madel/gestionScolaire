package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.PeriodeUniversitaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PeriodeUniversitaireRepository extends JpaRepository<PeriodeUniversitaire, UUID> {

    List<PeriodeUniversitaire> findByAnneeId(UUID anneeId);
}
