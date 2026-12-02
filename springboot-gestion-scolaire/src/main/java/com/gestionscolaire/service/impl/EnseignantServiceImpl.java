package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EnseignantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EnseignantServiceImpl implements EnseignantService {

    private final EnseignantRepository enseignantRepository;
    private final SecurityService securityService;

    @Override
    public Enseignant create(Enseignant enseignant) {
        if (enseignant.getMatriculeEnseignant() == null || enseignant.getMatriculeEnseignant().isBlank()) {
            enseignant.setMatriculeEnseignant(genererMatricule());
        }
        return enseignantRepository.save(enseignant);
    }

    @Override
    public String genererMatricule() {
        String annee = String.valueOf(Year.now().getValue());
        long sequence;
        String candidat;
        do {
            sequence = enseignantRepository.count() + 1;
            candidat = "ENS-" + annee + "-" + String.format("%03d", sequence);
        } while (enseignantRepository.existsByMatriculeEnseignant(candidat));
        return candidat;
    }

    @Override
    public Enseignant update(UUID id, Enseignant enseignant) {
        findById(id);
        enseignant.setId(id);
        return enseignantRepository.save(enseignant);
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findById(UUID id) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        securityService.verifierMemeEtablissement(enseignant.getEtablissementId());
        return enseignant;
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findByMatricule(String matricule) {
        return enseignantRepository.findByMatriculeEnseignant(matricule)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun enseignant avec le matricule " + matricule));
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findByUtilisateurId(UUID utilisateurId) {
        return enseignantRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun enseignant lié à cet utilisateur."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enseignant> findAll() {
        return enseignantRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enseignant> rechercherParNom(String motCle) {
        return enseignantRepository.rechercherParNom(TenantContext.get(), motCle);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> rechercherParNom(String motCle, Pageable pageable) {
        return enseignantRepository.rechercherParNom(TenantContext.get(), motCle, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> findAll(Pageable pageable) {
        return enseignantRepository.findByEtablissementId(TenantContext.get(), pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        enseignantRepository.deleteById(id);
    }
}
