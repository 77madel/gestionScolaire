package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class UtilisateurServiceImpl implements UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    public Utilisateur create(Utilisateur utilisateur) {
        if (utilisateurRepository.existsByLogin(utilisateur.getLogin())) {
            throw new IllegalArgumentException("Ce login est déjà utilisé : " + utilisateur.getLogin());
        }
        return utilisateurRepository.save(utilisateur);
    }

    @Override
    public Utilisateur update(UUID id, Utilisateur utilisateur) {
        findById(id);
        utilisateur.setId(id);
        return utilisateurRepository.save(utilisateur);
    }

    @Override
    @Transactional(readOnly = true)
    public Utilisateur findById(UUID id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }

    @Override
    @Transactional(readOnly = true)
    public Utilisateur findByLogin(String login) {
        return utilisateurRepository.findByLogin(login)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun utilisateur avec le login " + login));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findAll() {
        return utilisateurRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findByRole(Role role) {
        return utilisateurRepository.findByRole(role);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Utilisateur> findByRole(Role role, Pageable pageable) {
        return utilisateurRepository.findByRole(role, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Utilisateur> findAll(Pageable pageable) {
        return utilisateurRepository.findAll(pageable);
    }

    @Override
    public void desactiverCompte(UUID id) {
        Utilisateur utilisateur = findById(id);
        utilisateur.setStatutActif(Boolean.FALSE);
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public void activerCompte(UUID id) {
        Utilisateur utilisateur = findById(id);
        utilisateur.setStatutActif(Boolean.TRUE);
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        utilisateurRepository.deleteById(id);
    }
}
