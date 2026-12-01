package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.service.AnneeScolaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AnneeScolaireServiceImpl implements AnneeScolaireService {

    private final AnneeScolaireRepository anneeScolaireRepository;

    @Override
    public AnneeScolaire create(AnneeScolaire anneeScolaire) {
        return anneeScolaireRepository.save(anneeScolaire);
    }

    @Override
    public AnneeScolaire update(UUID id, AnneeScolaire anneeScolaire) {
        findById(id);
        anneeScolaire.setId(id);
        return anneeScolaireRepository.save(anneeScolaire);
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findById(UUID id) {
        return anneeScolaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findActive() {
        return anneeScolaireRepository.findByStatut(StatutAnneeScolaire.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune année scolaire active n'est définie"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnneeScolaire> findAll() {
        return anneeScolaireRepository.findAll();
    }

    @Override
    public AnneeScolaire activer(UUID id) {
        AnneeScolaire nouvelle = findById(id);

        // Une seule année active à la fois : l'ancienne (si différente) est automatiquement archivée.
        anneeScolaireRepository.findByStatut(StatutAnneeScolaire.ACTIVE)
                .filter(actuelle -> !actuelle.getId().equals(id))
                .ifPresent(actuelle -> {
                    actuelle.setStatut(StatutAnneeScolaire.ARCHIVEE);
                    anneeScolaireRepository.save(actuelle);
                });

        nouvelle.setStatut(StatutAnneeScolaire.ACTIVE);
        return anneeScolaireRepository.save(nouvelle);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        anneeScolaireRepository.deleteById(id);
    }
}
