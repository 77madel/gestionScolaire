package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.StatutJustificatif;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JustificatifRepository extends JpaRepository<Justificatif, UUID> {

    List<Justificatif> findByEtablissementIdOrderByDeposeLeDesc(UUID etablissementId);

    List<Justificatif> findByEleveIdIn(Collection<UUID> eleveIds);

    List<Justificatif> findByEleveIdInAndStatut(Collection<UUID> eleveIds, StatutJustificatif statut);
}
