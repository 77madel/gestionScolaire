package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ReglageMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageMessageRepository extends JpaRepository<ReglageMessage, UUID> {
}
