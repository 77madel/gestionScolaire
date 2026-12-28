package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Tarif;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TarifRepository extends JpaRepository<Tarif, UUID> {

    boolean existsByFormationId(UUID formationId);

    List<Tarif> findByAnneeIdAndRemplaceLeIsNull(UUID anneeId);

    Optional<Tarif> findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(UUID anneeId, UUID formationId, int niveau, String statut);
}
