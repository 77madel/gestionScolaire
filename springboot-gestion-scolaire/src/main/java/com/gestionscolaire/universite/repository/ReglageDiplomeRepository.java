package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageDiplome;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageDiplomeRepository extends JpaRepository<ReglageDiplome, UUID> {
}
