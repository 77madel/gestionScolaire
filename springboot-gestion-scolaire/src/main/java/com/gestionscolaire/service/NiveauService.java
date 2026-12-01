package com.gestionscolaire.service;

import com.gestionscolaire.model.Niveau;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NiveauService {
    Niveau create(Niveau niveau);
    Niveau update(UUID id, Niveau niveau);
    Niveau findById(UUID id);
    List<Niveau> findAll();

    /** Renvoie le niveau suivant dans la progression (utilisé pour proposer le passage). */
    Optional<Niveau> niveauSuivant(Integer ordreActuel);

    void deleteById(UUID id);
}
