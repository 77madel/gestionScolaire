package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Enseignant;

import java.util.List;
import java.util.UUID;

public interface EnseignantService {
    Enseignant create(Enseignant enseignant);
    Enseignant update(UUID id, Enseignant enseignant);
    Enseignant findById(UUID id);
    Enseignant findByMatricule(String matricule);
    /** Résout l'enseignant lié au compte utilisateur connecté - sert à "mes cours du jour" (cf. ABS-01). */
    Enseignant findByUtilisateurId(UUID utilisateurId);
    List<Enseignant> findAll();
    List<Enseignant> rechercherParNom(String motCle);
    Page<Enseignant> rechercherParNom(String motCle, Pageable pageable);
    Page<Enseignant> findAll(Pageable pageable);
    void deleteById(UUID id);
}
