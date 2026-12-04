package com.gestionscolaire.repository;

import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DemandeTransfertEleveRepository extends JpaRepository<DemandeTransfertEleve, UUID> {

    List<DemandeTransfertEleve> findByEtablissementDestinationIdAndStatut(UUID etablissementDestinationId, StatutDemandeTransfert statut);

    List<DemandeTransfertEleve> findByEtablissementOrigineId(UUID etablissementOrigineId);

    boolean existsByEleveOrigineIdAndStatut(UUID eleveOrigineId, StatutDemandeTransfert statut);
}
