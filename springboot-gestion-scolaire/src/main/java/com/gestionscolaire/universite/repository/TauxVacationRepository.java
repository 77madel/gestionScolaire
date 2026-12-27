package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.TauxVacation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TauxVacationRepository extends JpaRepository<TauxVacation, UUID> {

    List<TauxVacation> findByEtablissementIdOrderByDepuisDesc(UUID etablissementId);
}
