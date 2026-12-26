package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.TypeDemande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TypeDemandeRepository extends JpaRepository<TypeDemande, UUID> {

    List<TypeDemande> findByEtablissementIdOrderByPosition(UUID etablissementId);
}
