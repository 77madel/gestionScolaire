package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.EcheanceScolarite;
import com.gestionscolaire.repository.EcheanceScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EcheanceScolariteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EcheanceScolariteServiceImpl implements EcheanceScolariteService {

    private final EcheanceScolariteRepository echeanceScolariteRepository;
    private final SecurityService securityService;

    @Override
    public EcheanceScolarite create(EcheanceScolarite echeance) {
        return echeanceScolariteRepository.save(echeance);
    }

    @Override
    public EcheanceScolarite update(UUID id, EcheanceScolarite echeance) {
        findById(id);
        echeance.setId(id);
        return echeanceScolariteRepository.save(echeance);
    }

    @Override
    @Transactional(readOnly = true)
    public EcheanceScolarite findById(UUID id) {
        EcheanceScolarite echeance = echeanceScolariteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Échéance de scolarité", id));
        securityService.verifierMemeEtablissement(echeance.getEtablissementId());
        return echeance;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EcheanceScolarite> findByAnneeScolaire(UUID anneeScolaireId) {
        return echeanceScolariteRepository.findByAnneeScolaireIdAndEtablissementIdOrderByDateEcheanceAsc(anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        echeanceScolariteRepository.deleteById(id);
    }
}
