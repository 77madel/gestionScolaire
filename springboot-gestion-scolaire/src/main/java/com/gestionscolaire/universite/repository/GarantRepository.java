package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Garant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface GarantRepository extends JpaRepository<Garant, UUID> {

    List<Garant> findByEtablissementId(UUID etablissementId);

    List<Garant> findByEleveIdIn(Collection<UUID> eleveIds);

    List<Garant> findByUtilisateurId(UUID utilisateurId);

    boolean existsByEleveIdAndUtilisateurId(UUID eleveId, UUID utilisateurId);

    boolean existsByUtilisateurId(UUID utilisateurId);
}
