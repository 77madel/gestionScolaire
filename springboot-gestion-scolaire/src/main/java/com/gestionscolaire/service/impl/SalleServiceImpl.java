package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.SalleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class SalleServiceImpl implements SalleService {

    private final SalleRepository salleRepository;
    private final SecurityService securityService;

    @Override
    public Salle create(Salle salle) {
        return salleRepository.save(salle);
    }

    @Override
    public Salle update(UUID id, Salle salle) {
        findById(id);
        salle.setId(id);
        return salleRepository.save(salle);
    }

    @Override
    @Transactional(readOnly = true)
    public Salle findById(UUID id) {
        Salle salle = salleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Salle", id));
        securityService.verifierMemeEtablissement(salle.getEtablissementId());
        return salle;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Salle> findAll() {
        return salleRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        salleRepository.deleteById(id);
    }
}
