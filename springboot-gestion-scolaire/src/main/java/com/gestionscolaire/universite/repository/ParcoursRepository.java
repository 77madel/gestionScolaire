package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Parcours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ParcoursRepository extends JpaRepository<Parcours, UUID> {
    List<Parcours> findByEtablissementIdOrderByDomaineAscMentionAscLibelleAsc(UUID etablissementId);

    boolean existsByEtablissementIdAndDomaineIgnoreCaseAndMentionIgnoreCaseAndLibelleIgnoreCase(
            UUID etablissementId, String domaine, String mention, String libelle);
}
