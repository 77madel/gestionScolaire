package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.DroitTemporaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DroitTemporaireRepository extends JpaRepository<DroitTemporaire, UUID> {

    List<DroitTemporaire> findByEtablissementIdOrderByJusquAu(UUID etablissementId);

    List<DroitTemporaire> findByUtilisateurIdAndJusquAuGreaterThanEqual(UUID utilisateurId, LocalDate jour);

    Optional<DroitTemporaire> findByUtilisateurIdAndDroit(UUID utilisateurId, Droit droit);
}
