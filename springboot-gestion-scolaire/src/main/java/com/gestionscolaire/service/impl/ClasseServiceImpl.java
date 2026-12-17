package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.ClasseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ClasseServiceImpl implements ClasseService {

    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final SecurityService securityService;

    @Override
    public Classe create(Classe classe) {
        verifierCoherenceEtablissement(classe);
        return classeRepository.save(classe);
    }

    @Override
    public Classe update(UUID id, Classe classe) {
        findById(id);
        verifierCoherenceEtablissement(classe);
        classe.setId(id);
        return classeRepository.save(classe);
    }

    /** Le niveau, l'année scolaire et le professeur principal (payload) pourraient référencer un autre établissement. */
    private void verifierCoherenceEtablissement(Classe classe) {
        securityService.verifierMemeEtablissement(classe.getNiveau().getEtablissementId());
        securityService.verifierMemeEtablissement(classe.getAnneeScolaire().getEtablissementId());
        if (classe.getFiliere() != null) {
            securityService.verifierMemeEtablissement(classe.getFiliere().getEtablissementId());
        }
        if (classe.getProfesseurPrincipal() != null) {
            securityService.verifierMemeEtablissement(classe.getProfesseurPrincipal().getEtablissementId());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Classe findById(UUID id) {
        Classe classe = classeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", id));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        return classe;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Classe> findByAnneeScolaire(UUID anneeScolaireId) {
        return classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Classe> findByAnneeScolaire(UUID anneeScolaireId, Pageable pageable) {
        return classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeScolaireId, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Classe> findByNiveauEtAnnee(UUID niveauId, UUID anneeScolaireId) {
        return classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(niveauId, anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean peutAccueillirElevesSupplementaires(UUID classeId, int nbElevesSupplementaires) {
        Classe classe = findById(classeId);
        long effectifActuel = inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(classeId, StatutScolarite.SORTI);
        return (effectifActuel + nbElevesSupplementaires) <= classe.getEffectifMax();
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        classeRepository.deleteById(id);
    }
}
