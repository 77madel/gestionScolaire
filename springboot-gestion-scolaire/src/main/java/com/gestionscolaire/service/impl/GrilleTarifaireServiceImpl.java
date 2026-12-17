package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.GrilleTarifaire;
import com.gestionscolaire.repository.GrilleTarifaireRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.GrilleTarifaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class GrilleTarifaireServiceImpl implements GrilleTarifaireService {

    private final GrilleTarifaireRepository grilleTarifaireRepository;
    private final SecurityService securityService;

    @Override
    public GrilleTarifaire create(GrilleTarifaire grilleTarifaire) {
        verifierPasDeDoublon(grilleTarifaire, null);
        return grilleTarifaireRepository.save(grilleTarifaire);
    }

    @Override
    public GrilleTarifaire update(UUID id, GrilleTarifaire grilleTarifaire) {
        findById(id);
        verifierPasDeDoublon(grilleTarifaire, id);
        grilleTarifaire.setId(id);
        return grilleTarifaireRepository.save(grilleTarifaire);
    }

    /**
     * Un seul tarif par couple niveau/année (ou par couple classe/année s'il s'agit d'une
     * surcharge propre à une classe) - sinon lequel ferait foi pour le calcul du montant dû ?
     */
    private void verifierPasDeDoublon(GrilleTarifaire grilleTarifaire, UUID idAIgnorer) {
        UUID anneeScolaireId = grilleTarifaire.getAnneeScolaire().getId();
        var existant = grilleTarifaire.getClasse() != null
                ? grilleTarifaireRepository.findByClasseIdAndAnneeScolaireId(grilleTarifaire.getClasse().getId(), anneeScolaireId)
                : grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(grilleTarifaire.getNiveau().getId(), anneeScolaireId);
        existant.filter(e -> !e.getId().equals(idAIgnorer))
                .ifPresent(e -> {
                    String portee = grilleTarifaire.getClasse() != null ? "cette classe" : "ce niveau";
                    throw new RegleGestionException("Un tarif est déjà configuré pour " + portee + " sur cette année scolaire.");
                });
    }

    @Override
    @Transactional(readOnly = true)
    public GrilleTarifaire findById(UUID id) {
        GrilleTarifaire grilleTarifaire = grilleTarifaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Grille tarifaire", id));
        securityService.verifierMemeEtablissement(grilleTarifaire.getEtablissementId());
        return grilleTarifaire;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrilleTarifaire> findByAnneeScolaire(UUID anneeScolaireId) {
        return grilleTarifaireRepository.findByAnneeScolaireIdAndEtablissementId(anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        grilleTarifaireRepository.deleteById(id);
    }
}
