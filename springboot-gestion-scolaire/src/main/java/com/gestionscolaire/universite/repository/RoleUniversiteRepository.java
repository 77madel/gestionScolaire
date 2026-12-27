package com.gestionscolaire.universite.repository;

import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.universite.model.RoleUniversite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleUniversiteRepository extends JpaRepository<RoleUniversite, UUID> {

    List<RoleUniversite> findByEtablissementIdOrderByNom(UUID etablissementId);

    Optional<RoleUniversite> findByEtablissementIdAndBaseAndNomIsNull(UUID etablissementId, Role base);
}
