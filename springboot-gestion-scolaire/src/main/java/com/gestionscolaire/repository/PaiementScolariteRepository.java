package com.gestionscolaire.repository;

import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutPaiement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaiementScolariteRepository extends JpaRepository<PaiementScolarite, UUID> {

    List<PaiementScolarite> findByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId);

    List<PaiementScolarite> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutPaiement statut);

    Optional<PaiementScolarite> findByNumeroRecu(String numeroRecu);

    boolean existsByNumeroRecuAndEtablissementId(String numeroRecu, UUID etablissementId);

    long countByEtablissementId(UUID etablissementId);
}
