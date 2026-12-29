package com.gestionscolaire.acces;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DroitCompteRepository extends JpaRepository<DroitCompte, UUID> {

    List<DroitCompte> findByUtilisateurId(UUID utilisateurId);

    List<DroitCompte> findByEtablissementId(UUID etablissementId);

    Optional<DroitCompte> findByUtilisateurIdAndDroit(UUID utilisateurId, DroitEcole droit);
}
