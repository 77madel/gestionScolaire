package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.UniteEnseignement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UniteEnseignementRepository extends JpaRepository<UniteEnseignement, UUID> {
    List<UniteEnseignement> findBySemestreIdOrderByCodeAsc(UUID semestreId);

    boolean existsBySemestreIdAndCodeIgnoreCase(UUID semestreId, String code);
}
