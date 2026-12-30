package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.RoleCompte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RoleCompteRepository extends JpaRepository<RoleCompte, UUID> {

    List<RoleCompte> findByEtablissementId(UUID etablissementId);

    List<RoleCompte> findByRoleId(UUID roleId);
}
