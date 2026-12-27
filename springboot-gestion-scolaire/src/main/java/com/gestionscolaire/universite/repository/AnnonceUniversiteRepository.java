package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.AnnonceUniversite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AnnonceUniversiteRepository extends JpaRepository<AnnonceUniversite, UUID> {

    List<AnnonceUniversite> findByAnneeIdOrderByPublieeLeDesc(UUID anneeId);
}
