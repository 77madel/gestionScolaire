package com.gestionscolaire.service;

import com.gestionscolaire.model.Tuteur;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface TuteurService {
    Tuteur create(Tuteur tuteur);
    Tuteur update(UUID id, Tuteur tuteur);
    Tuteur findById(UUID id);
    List<Tuteur> findByEleve(UUID eleveId);
    Tuteur findContactPrincipal(UUID eleveId);

    /** Liste globale des tuteurs (tous élèves), avec recherche optionnelle. */
    Page<Tuteur> rechercher(String q, Pageable pageable);

    void deleteById(UUID id);
}
