package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.PaiementScolariteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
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
        if (paiement.getNumeroRecu() == null || paiement.getNumeroRecu().isBlank()) {
            paiement.setNumeroRecu(genererNumeroRecu());
        }
        return paiementScolariteRepository.save(paiement);
    }

    /** Numéro de reçu attribué par le serveur, jamais fourni par le client - cf. PaiementScolariteController. */
    private String genererNumeroRecu() {
        UUID etablissementId = TenantContext.get();
        String annee = String.valueOf(Year.now().getValue());
        long sequence;
        String candidat;
        do {
            sequence = paiementScolariteRepository.countByEtablissementId(etablissementId) + 1;
            candidat = "RECU-" + annee + "-" + String.format("%04d", sequence);
        } while (paiementScolariteRepository.existsByNumeroRecuAndEtablissementId(candidat, etablissementId));
        return candidat;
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

    @Override
    @Transactional(readOnly = true)
    public List<PaiementScolarite> findSupprimes() {
        return paiementScolariteRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public PaiementScolarite restaurer(UUID id) {
        if (paiementScolariteRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Paiement scolarité", id);
        }
        return findById(id);
    }
}
