package com.gestionscolaire.service;

import com.gestionscolaire.model.Salle;

import java.util.List;
import java.util.UUID;

public interface SalleService {
    Salle create(Salle salle);
    Salle update(UUID id, Salle salle);
    Salle findById(UUID id);
    List<Salle> findAll();
    void deleteById(UUID id);
}
