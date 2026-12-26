package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SupportCours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface SupportCoursRepository extends JpaRepository<SupportCours, UUID> {

    List<SupportCours> findByAnneeIdAndEcCodeOrderByPublieLeDesc(UUID anneeId, String ecCode);

    boolean existsByGroupeId(UUID groupeId);

    List<SupportCours> findByEtablissementIdAndAnnonceLeIsNullAndPublieLeLessThanEqual(UUID etablissementId, LocalDateTime maintenant);
}
