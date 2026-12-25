package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.AffectationCours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AffectationCoursRepository extends JpaRepository<AffectationCours, UUID> {

    List<AffectationCours> findByGroupeIdIn(Collection<UUID> groupeIds);

    List<AffectationCours> findByEcIdAndGroupeIdIn(UUID ecId, Collection<UUID> groupeIds);

    List<AffectationCours> findByEcIdIn(Collection<UUID> ecIds);

    List<AffectationCours> findByEnseignantId(UUID enseignantId);

    boolean existsByGroupeId(UUID groupeId);
}
