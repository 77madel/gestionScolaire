package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.ParametrageEvaluation;
import com.gestionscolaire.repository.ParametrageEvaluationRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.ParametrageEvaluationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ParametrageEvaluationServiceImpl implements ParametrageEvaluationService {

    private final ParametrageEvaluationRepository parametrageEvaluationRepository;
    private final SecurityService securityService;

    @Override
    public ParametrageEvaluation create(ParametrageEvaluation parametrage) {
        verifierUnicite(parametrage, null);
        return parametrageEvaluationRepository.save(parametrage);
    }

    @Override
    public ParametrageEvaluation update(UUID id, ParametrageEvaluation parametrage) {
        findById(id);
        verifierUnicite(parametrage, id);
        parametrage.setId(id);
        return parametrageEvaluationRepository.save(parametrage);
    }

    private void verifierUnicite(ParametrageEvaluation parametrage, UUID idExclu) {
        parametrageEvaluationRepository
                .findByNiveauIdAndMatiereIdAndTypeEvaluation(
                        parametrage.getNiveau().getId(), parametrage.getMatiere().getId(), parametrage.getTypeEvaluation())
                .filter(existant -> !existant.getId().equals(idExclu))
                .ifPresent(existant -> {
                    throw new RegleGestionException(
                            "Ce type d'évaluation est déjà paramétré pour ce niveau et cette matière.");
                });
    }

    @Override
    @Transactional(readOnly = true)
    public ParametrageEvaluation findById(UUID id) {
        ParametrageEvaluation parametrage = parametrageEvaluationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paramétrage d'évaluation", id));
        securityService.verifierMemeEtablissement(parametrage.getEtablissementId());
        return parametrage;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParametrageEvaluation> findByNiveauEtMatiere(UUID niveauId, UUID matiereId) {
        return parametrageEvaluationRepository.findByNiveauIdAndMatiereId(niveauId, matiereId);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        parametrageEvaluationRepository.deleteById(id);
    }
}
