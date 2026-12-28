package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Indisponibilite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface IndisponibiliteRepository extends JpaRepository<Indisponibilite, UUID> {

    List<Indisponibilite> findByEtablissementIdOrderByDebutAsc(UUID etablissementId);

    List<Indisponibilite> findByEnseignantIdIn(Collection<UUID> enseignantIds);
}
