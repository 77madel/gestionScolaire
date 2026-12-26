package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.RendezVousMemoire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RendezVousMemoireRepository extends JpaRepository<RendezVousMemoire, UUID> {

    List<RendezVousMemoire> findByMemoireIdOrderByJourDesc(UUID memoireId);
}
