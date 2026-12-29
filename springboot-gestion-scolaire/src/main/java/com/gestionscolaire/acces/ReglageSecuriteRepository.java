package com.gestionscolaire.acces;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageSecuriteRepository extends JpaRepository<ReglageSecurite, UUID> {
}
