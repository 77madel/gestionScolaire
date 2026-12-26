package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageBibliotheque;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageBibliothequeRepository extends JpaRepository<ReglageBibliotheque, UUID> {
}
