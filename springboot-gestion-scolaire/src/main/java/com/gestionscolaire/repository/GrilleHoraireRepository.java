package com.gestionscolaire.repository;

import com.gestionscolaire.model.GrilleHoraire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GrilleHoraireRepository extends JpaRepository<GrilleHoraire, UUID> {

    List<GrilleHoraire> findByEtablissementId(UUID etablissementId);
}
