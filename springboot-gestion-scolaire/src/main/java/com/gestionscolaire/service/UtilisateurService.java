package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;

import java.util.List;
import java.util.UUID;

public interface UtilisateurService {
    Utilisateur create(Utilisateur utilisateur);
    Utilisateur update(UUID id, Utilisateur utilisateur);
    Utilisateur findById(UUID id);
    Utilisateur findByLogin(String login);
    List<Utilisateur> findAll();
    List<Utilisateur> findByRole(Role role);
    Page<Utilisateur> findByRole(Role role, Pageable pageable);
    Page<Utilisateur> findAll(Pageable pageable);
    void desactiverCompte(UUID id);
    void activerCompte(UUID id);
    void deleteById(UUID id);
}
