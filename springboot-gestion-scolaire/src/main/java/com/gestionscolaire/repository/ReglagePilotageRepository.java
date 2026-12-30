package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglagePilotage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglagePilotageRepository extends JpaRepository<ReglagePilotage, UUID> {

    default ReglagePilotage de(UUID etablissement) {
        return findById(etablissement).orElseGet(() -> ReglagePilotage.builder().etablissementId(etablissement).build());
    }
}
