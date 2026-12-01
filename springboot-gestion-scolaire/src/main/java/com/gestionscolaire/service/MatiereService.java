package com.gestionscolaire.service;

import com.gestionscolaire.model.Matiere;

import java.util.List;
import java.util.UUID;

public interface MatiereService {
    Matiere create(Matiere matiere);
    Matiere update(UUID id, Matiere matiere);
    Matiere findById(UUID id);
    List<Matiere> findAll();
    void deleteById(UUID id);
}
