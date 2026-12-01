package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.service.EnseignantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EnseignantServiceImpl implements EnseignantService {

    private final EnseignantRepository enseignantRepository;

    @Override
    public Enseignant create(Enseignant enseignant) {
        return enseignantRepository.save(enseignant);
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
        return enseignantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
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
        return enseignantRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enseignant> rechercherParNom(String motCle) {
        return enseignantRepository.findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(motCle, motCle);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> rechercherParNom(String motCle, Pageable pageable) {
        return enseignantRepository.findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(motCle, motCle, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> findAll(Pageable pageable) {
        return enseignantRepository.findAll(pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        enseignantRepository.deleteById(id);
    }
}
