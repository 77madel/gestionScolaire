package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Classe;

import java.util.List;
import java.util.UUID;

public interface ClasseService {
    Classe create(Classe classe);
    Classe update(UUID id, Classe classe);
    Classe findById(UUID id);
    List<Classe> findByAnneeScolaire(UUID anneeScolaireId);
    Page<Classe> findByAnneeScolaire(UUID anneeScolaireId, Pageable pageable);
    List<Classe> findByNiveauEtAnnee(UUID niveauId, UUID anneeScolaireId);

    /** Vérifie que l'effectif actuel de la classe ne dépasse pas la capacité maximale. */
    boolean peutAccueillirElevesSupplementaires(UUID classeId, int nbElevesSupplementaires);

    void deleteById(UUID id);
}
