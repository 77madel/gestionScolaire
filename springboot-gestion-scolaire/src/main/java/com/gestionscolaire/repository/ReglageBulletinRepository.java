package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglageBulletin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglageBulletinRepository extends JpaRepository<ReglageBulletin, UUID> {

    default ReglageBulletin de(UUID ecole) {
        return findById(ecole).orElseGet(() -> ReglageBulletin.builder().etablissementId(ecole).build());
    }
}
