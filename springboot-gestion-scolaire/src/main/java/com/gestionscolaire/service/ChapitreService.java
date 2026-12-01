package com.gestionscolaire.service;

import com.gestionscolaire.model.Chapitre;

import java.util.List;
import java.util.UUID;

public interface ChapitreService {

    /** Arborescence complète (racines + sous-chapitres) d'un cours, triée par ordre. */
    List<Chapitre> findByCours(UUID coursId);

    Chapitre findById(UUID id);

    Chapitre create(Chapitre chapitre);

    Chapitre update(UUID id, Chapitre chapitre);

    void deleteById(UUID id);
}
