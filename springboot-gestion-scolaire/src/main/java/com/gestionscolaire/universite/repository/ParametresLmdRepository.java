package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ParametresLmd;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ParametresLmdRepository extends JpaRepository<ParametresLmd, UUID> {
}
