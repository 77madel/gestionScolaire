package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AffectationEnseignantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AffectationEnseignantServiceImpl implements AffectationEnseignantService {

    private final AffectationEnseignantRepository affectationEnseignantRepository;
    private final SecurityService securityService;

    /**
     * Vérifie automatiquement la charge horaire totale de l'enseignant avant d'ajouter
     * l'affectation, si une charge maximale contractuelle est renseignée sur sa fiche - cf. CLS-06.
     */
    @Override
    public AffectationEnseignant affecter(AffectationEnseignant affectation) {
        BigDecimal volumeHoraireMaxEnseignant = affectation.getEnseignant().getVolumeHoraireMax();

        if (volumeHoraireMaxEnseignant != null) {
            List<AffectationEnseignant> existantes = affectationEnseignantRepository
                    .findByEnseignantIdAndAnneeScolaireId(
                            affectation.getEnseignant().getId(), affectation.getAnneeScolaire().getId());

            BigDecimal chargeActuelle = existantes.stream()
                    .map(AffectationEnseignant::getVolumeHoraire)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal chargeApres = chargeActuelle.add(affectation.getVolumeHoraire());
            if (chargeApres.compareTo(volumeHoraireMaxEnseignant) > 0) {
                throw new RegleGestionException(
                        "Cette affectation porterait la charge horaire de l'enseignant à " + chargeApres
                                + " h/semaine, au-delà du maximum autorisé (" + volumeHoraireMaxEnseignant + " h).");
            }
        }

        return affectationEnseignantRepository.save(affectation);
    }

    @Override
    @Transactional(readOnly = true)
    public AffectationEnseignant findById(UUID id) {
        AffectationEnseignant affectation = affectationEnseignantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affectation enseignant", id));
        securityService.verifierMemeEtablissement(affectation.getEtablissementId());
        return affectation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AffectationEnseignant> findByEnseignant(UUID enseignantId, UUID anneeScolaireId) {
        return affectationEnseignantRepository.findByEnseignantIdAndAnneeScolaireIdAndEtablissementId(
                enseignantId, anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AffectationEnseignant> findByClasse(UUID classeId, UUID anneeScolaireId) {
        return affectationEnseignantRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(
                classeId, anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        affectationEnseignantRepository.deleteById(id);
    }
}
