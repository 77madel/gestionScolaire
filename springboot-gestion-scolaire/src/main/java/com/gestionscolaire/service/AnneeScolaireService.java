package com.gestionscolaire.service;

import com.gestionscolaire.model.AnneeScolaire;

import java.util.List;
import java.util.UUID;

public interface AnneeScolaireService {
    AnneeScolaire create(AnneeScolaire anneeScolaire);
    AnneeScolaire update(UUID id, AnneeScolaire anneeScolaire);
    AnneeScolaire findById(UUID id);
    AnneeScolaire findActive();
    List<AnneeScolaire> findAll();

    /** Active cette année scolaire et archive automatiquement l'ancienne année active (une seule à la fois). */
    AnneeScolaire activer(UUID id);

    void deleteById(UUID id);
}
