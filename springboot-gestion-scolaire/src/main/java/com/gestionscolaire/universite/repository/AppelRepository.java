package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Appel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AppelRepository extends JpaRepository<Appel, UUID> {
}
