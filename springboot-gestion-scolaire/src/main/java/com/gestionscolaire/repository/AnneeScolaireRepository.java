package com.gestionscolaire.repository;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnneeScolaireRepository extends JpaRepository<AnneeScolaire, UUID> {

    List<AnneeScolaire> findByEtablissementId(UUID etablissementId);

    Optional<AnneeScolaire> findByLibelle(String libelle);

    Optional<AnneeScolaire> findByStatut(StatutAnneeScolaire statut);

    Optional<AnneeScolaire> findByStatutAndEtablissementId(StatutAnneeScolaire statut, UUID etablissementId);
}
