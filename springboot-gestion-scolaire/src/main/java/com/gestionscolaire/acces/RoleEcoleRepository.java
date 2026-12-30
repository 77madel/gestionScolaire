package com.gestionscolaire.acces;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RoleEcoleRepository extends JpaRepository<RoleEcole, UUID> {

    List<RoleEcole> findByEtablissementIdOrderByNom(UUID etablissementId);
}
