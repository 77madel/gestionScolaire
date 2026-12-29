package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.CycleNonAutoriseException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NiveauService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NiveauServiceImpl implements NiveauService {

    private final NiveauRepository niveauRepository;
    private final SecurityService securityService;
    private final EtablissementRepository etablissementRepository;

    @Override
    public Niveau create(Niveau niveau) {
        verifierCycleAutorise(niveau, TenantContext.get());
        return niveauRepository.save(niveau);
    }

    @Override
    public Niveau update(UUID id, Niveau niveau) {
        Niveau existant = findById(id);
        verifierCycleAutorise(niveau, existant.getEtablissementId());
        niveau.setId(id);
        return niveauRepository.save(niveau);
    }

    /** Un niveau ne peut appartenir qu'à un cycle ouvert par le profil de son établissement. */
    private void verifierCycleAutorise(Niveau niveau, UUID etablissementId) {
        if (niveau.getCycle() == null) {
            throw new RegleGestionException("Le cycle du niveau est obligatoire.");
        }
        if (niveau.getBareme() != null && niveau.getBareme() != 10 && niveau.getBareme() != 20) {
            throw new RegleGestionException("Un niveau est noté sur 10 ou sur 20.");
        }
        Etablissement etablissement = etablissementRepository.findById(etablissementId)
                .orElseThrow(() -> new ResourceNotFoundException("Etablissement", etablissementId));
        if (!etablissement.getProfil().autorise(niveau.getCycle())) {
            throw new CycleNonAutoriseException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Niveau findById(UUID id) {
        Niveau niveau = niveauRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", id));
        securityService.verifierMemeEtablissement(niveau.getEtablissementId());
        return niveau;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Niveau> findAll() {
        return niveauRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Niveau> niveauSuivant(Integer ordreActuel) {
        return niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(ordreActuel, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        niveauRepository.deleteById(id);
    }
}
