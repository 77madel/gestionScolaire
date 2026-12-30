package com.gestionscolaire.repository;

import com.gestionscolaire.model.ReglagePassage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReglagePassageRepository extends JpaRepository<ReglagePassage, UUID> {

    default ReglagePassage de(UUID ecole) {
        return findById(ecole).orElseGet(() -> ReglagePassage.builder().etablissementId(ecole).build());
    }
}
