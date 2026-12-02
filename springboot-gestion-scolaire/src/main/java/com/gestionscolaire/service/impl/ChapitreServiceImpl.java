package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Chapitre;
import com.gestionscolaire.repository.ChapitreRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.ChapitreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ChapitreServiceImpl implements ChapitreService {

    private final ChapitreRepository chapitreRepository;
    private final SecurityService securityService;

    @Override
    @Transactional(readOnly = true)
    public List<Chapitre> findByCours(UUID coursId) {
        return chapitreRepository.findByCoursIdOrderByOrdre(coursId);
    }

    @Override
    @Transactional(readOnly = true)
    public Chapitre findById(UUID id) {
        Chapitre chapitre = chapitreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Chapitre", id));
        securityService.verifierMemeEtablissement(chapitre.getEtablissementId());
        return chapitre;
    }

    @Override
    public Chapitre create(Chapitre chapitre) {
        securityService.verifierProprietaireCours(chapitre.getCours().getEnseignant().getId());
        return chapitreRepository.save(chapitre);
    }

    @Override
    public Chapitre update(UUID id, Chapitre chapitre) {
        Chapitre existant = findById(id);
        securityService.verifierProprietaireCours(existant.getCours().getEnseignant().getId());
        chapitre.setId(id);
        return chapitreRepository.save(chapitre);
    }

    @Override
    public void deleteById(UUID id) {
        Chapitre existant = findById(id);
        securityService.verifierProprietaireCours(existant.getCours().getEnseignant().getId());
        chapitreRepository.deleteById(id);
    }
}
