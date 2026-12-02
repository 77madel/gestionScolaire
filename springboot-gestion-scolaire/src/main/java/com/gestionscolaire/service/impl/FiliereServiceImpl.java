package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Filiere;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.FiliereService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class FiliereServiceImpl implements FiliereService {

    private final FiliereRepository filiereRepository;
    private final SecurityService securityService;

    @Override
    public Filiere create(Filiere filiere) {
        return filiereRepository.save(filiere);
    }

    @Override
    public Filiere update(UUID id, Filiere filiere) {
        findById(id);
        filiere.setId(id);
        return filiereRepository.save(filiere);
    }

    @Override
    @Transactional(readOnly = true)
    public Filiere findById(UUID id) {
        Filiere filiere = filiereRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Filière", id));
        securityService.verifierMemeEtablissement(filiere.getEtablissementId());
        return filiere;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Filiere> findAll() {
        return filiereRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        filiereRepository.deleteById(id);
    }
}
