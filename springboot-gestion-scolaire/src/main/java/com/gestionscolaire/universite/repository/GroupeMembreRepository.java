package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.GroupeMembre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface GroupeMembreRepository extends JpaRepository<GroupeMembre, UUID> {

    List<GroupeMembre> findByGroupeIdIn(Collection<UUID> groupeIds);

    List<GroupeMembre> findByInscriptionId(UUID inscriptionId);

    boolean existsByGroupeId(UUID groupeId);
}
