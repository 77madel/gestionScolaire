package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Enseignant;

import java.util.List;
import java.util.UUID;

public interface EnseignantService {
    Enseignant create(Enseignant enseignant);
    /**
     * Crée la fiche enseignant et son compte de connexion (rôle ENSEIGNANT) ensemble - sinon rien
     * ne relie jamais les deux (cf. docs/BUGS.md : un enseignant créé sans compte n'apparaît
     * jamais dans la gestion des utilisateurs, ce qui déroutait l'administration). L'identifiant
     * de connexion est généré automatiquement à partir du nom/prénom (cf. UtilisateurService.genererLoginUnique).
     */
    Enseignant creerAvecCompte(Enseignant enseignant);
    Enseignant update(UUID id, Enseignant enseignant);
    Enseignant findById(UUID id);
    Enseignant findByMatricule(String matricule);
    /** Génère un matricule unique (ex. ENS-2026-001) - utilisé par create() quand aucun n'est fourni. */
    String genererMatricule();
    /** Résout l'enseignant lié au compte utilisateur connecté - sert à "mes cours du jour" (cf. ABS-01). */
    Enseignant findByUtilisateurId(UUID utilisateurId);
    List<Enseignant> findAll();
    List<Enseignant> rechercherParNom(String motCle);
    Page<Enseignant> rechercherParNom(String motCle, Pageable pageable);
    Page<Enseignant> findAll(Pageable pageable);
    void deleteById(UUID id);
}
