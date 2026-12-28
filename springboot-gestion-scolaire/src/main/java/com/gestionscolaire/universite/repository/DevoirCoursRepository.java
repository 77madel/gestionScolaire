package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DevoirCours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface DevoirCoursRepository extends JpaRepository<DevoirCours, UUID> {

    List<DevoirCours> findByAnneeIdAndEcCodeOrderByLimiteDesc(UUID anneeId, String ecCode);

    boolean existsByGroupeId(UUID groupeId);

    List<DevoirCours> findByEtablissementIdAndAnnonceLeIsNullAndPublieLeLessThanEqual(UUID etablissementId, LocalDateTime maintenant);

    List<DevoirCours> findByEtablissementIdAndAnnonceLeIsNotNullAndRappeleLeIsNullAndLimiteBetween(UUID etablissementId, LocalDateTime debut, LocalDateTime fin);
}
