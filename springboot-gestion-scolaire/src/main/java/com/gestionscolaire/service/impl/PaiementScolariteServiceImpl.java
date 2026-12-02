package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.PaiementScolariteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PaiementScolariteServiceImpl implements PaiementScolariteService {

    private final PaiementScolariteRepository paiementScolariteRepository;
    private final SecurityService securityService;

    @Override
    public PaiementScolarite enregistrerPaiement(PaiementScolarite paiement) {
        return paiementScolariteRepository.save(paiement);
    }

    @Override
    @Transactional(readOnly = true)
    public PaiementScolarite findById(UUID id) {
        PaiementScolarite paiement = paiementScolariteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement scolarité", id));
        securityService.verifierMemeEtablissement(paiement.getEtablissementId());
        return paiement;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaiementScolarite> findByEleveEtAnnee(UUID eleveId, UUID anneeScolaireId) {
        return paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        paiementScolariteRepository.deleteById(id);
    }
}
