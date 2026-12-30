package com.gestionscolaire.acces;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RoleEcoleCompteRepository extends JpaRepository<RoleEcoleCompte, UUID> {

    List<RoleEcoleCompte> findByUtilisateurId(UUID utilisateurId);

    List<RoleEcoleCompte> findByEtablissementId(UUID etablissementId);

    List<RoleEcoleCompte> findByRoleId(UUID roleId);
}
