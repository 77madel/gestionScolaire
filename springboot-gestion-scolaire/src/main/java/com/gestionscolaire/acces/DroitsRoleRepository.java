package com.gestionscolaire.acces;

import com.gestionscolaire.model.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DroitsRoleRepository extends JpaRepository<DroitsRole, UUID> {

    Optional<DroitsRole> findByEtablissementIdAndRole(UUID etablissementId, Role role);
}
