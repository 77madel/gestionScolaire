package com.gestionscolaire.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.EnseignantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** La fiche d'enseignant du compte connecté. */
@Component
@RequiredArgsConstructor
public class EnseignantConnecte {

    private final EnseignantRepository repository;
    private final AuteurCourant auteur;

    public Enseignant fiche() {
        return repository.findByUtilisateurId(auteur.id()).orElseThrow(() -> new AccessDeniedException("Aucun profil enseignant n'est lié à ce compte."));
    }

    public UUID id() {
        return fiche().getId();
    }
}
