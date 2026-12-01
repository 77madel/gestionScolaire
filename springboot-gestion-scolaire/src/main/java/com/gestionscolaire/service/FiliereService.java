package com.gestionscolaire.service;

import com.gestionscolaire.model.Filiere;

import java.util.List;
import java.util.UUID;

public interface FiliereService {
    Filiere create(Filiere filiere);
    Filiere update(UUID id, Filiere filiere);
    Filiere findById(UUID id);
    List<Filiere> findAll();
    void deleteById(UUID id);
}
